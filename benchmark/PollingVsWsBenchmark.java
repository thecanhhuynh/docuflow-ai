import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Pure Java 21 Benchmark: HTTP Polling (1s) vs WebSocket (STOMP) for N Virtual Users.
 *
 * Usage:
 *   java benchmark/PollingVsWsBenchmark.java [users=200] [durationSec=10] [baseUrl=http://localhost:8080]
 */
public class PollingVsWsBenchmark {

    private static final String DEFAULT_JWT_SECRET = "docuflow-ai-super-secret-jwt-key-minimum-32-chars!";
    private static final String FRONTEND_ORIGIN = "http://localhost:5173";

    public static void main(String[] args) throws Exception {
        int users = args.length >= 1 ? Integer.parseInt(args[0]) : 200;
        int durationSec = args.length >= 2 ? Integer.parseInt(args[1]) : 10;
        String baseUrl = args.length >= 3 ? args[2] : "http://localhost:8080";
        String jwtSecret = System.getenv().getOrDefault("JWT_SECRET", DEFAULT_JWT_SECRET);

        String jwt = generateHs256Jwt(jwtSecret, 1L, "benchmark@docuflow.ai", "USER", "PRO");

        System.out.println("==================================================================");
        System.out.printf("  DocuFlow AI Benchmark: %d Virtual Users x %d seconds%n", users, durationSec);
        System.out.printf("  Target: %s%n", baseUrl);
        System.out.println("==================================================================");

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .build();

        // Warmup & health check
        HttpResponse<String> health = httpClient.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        if (health.statusCode() != 200) {
            System.err.println("Backend is not healthy! Status: " + health.statusCode());
            return;
        }

        // Phase 1: HTTP Polling (1s)
        System.out.printf("%n[1/2] Running HTTP Polling (1s interval) with %d virtual users...%n", users);
        PollingResult pollingResult = runHttpPolling(httpClient, baseUrl, jwt, users, durationSec);

        // Cooldown 2s so backend CPU settles
        Thread.sleep(2000);

        // Phase 2: WebSocket (STOMP)
        System.out.printf("%n[2/2] Running WebSocket (STOMP) with %d virtual users...%n", users);
        WsResult wsResult = runWebSocketStomp(httpClient, baseUrl, jwt, users, durationSec);

        // Print Comparison Table
        System.out.println("\n==================== BENCHMARK RESULTS ====================");
        System.out.printf("%-34s | %-18s | %-18s%n", "Metric", "HTTP Polling (1s)", "WebSocket (STOMP)");
        System.out.println("-----------------------------------+--------------------+-------------------");
        System.out.printf("%-34s | %-18d | %-18d%n", "Virtual Users", users, users);
        System.out.printf("%-34s | %-18d | %-18d%n", "Duration (sec)", durationSec, durationSec);
        System.out.printf("%-34s | %-18d | %-18d%n", "HTTP Requests Sent (steady)", pollingResult.totalRequests, 0);
        System.out.printf("%-34s | %-18.1f | %-18.1f%n", "HTTP Requests / sec (RPS)", pollingResult.rps, 0.0);
        System.out.printf("%-34s | %-18d | %-18d%n", "HTTP Errors / Failed Conns", pollingResult.errors, wsResult.failedConnections);
        System.out.printf("%-34s | %-18.1f | %-18s%n", "HTTP Avg Latency (ms)", pollingResult.avgLatencyMs, "N/A (0 HTTP req)");
        System.out.printf("%-34s | %-18d | %-18s%n", "HTTP p95 Latency (ms)", pollingResult.p95LatencyMs, "N/A (0 HTTP req)");
        System.out.printf("%-34s | %-18d | %-18d%n", "Active WS Connections", 0, wsResult.connectedUsers);
        System.out.printf("%-34s | %-18s | %-18.1f%n", "WS Handshake Avg (ms)", "N/A", wsResult.avgHandshakeMs);
        System.out.printf("%-34s | %-18.1f | %-18.1f%n", "Data Transferred (KB)", pollingResult.bytesReceived / 1024.0, wsResult.bytesReceived / 1024.0);
        System.out.printf("%-34s | %-18.1f%% | %-18.1f%%%n", "Backend Process CPU (sample)", pollingResult.cpuPercent, wsResult.cpuPercent);
        System.out.println("===========================================================\n");
    }

    private static PollingResult runHttpPolling(
            HttpClient client, String baseUrl, String jwt, int users, int durationSec) throws Exception {
        URI jobsUri = URI.create(baseUrl + "/api/jobs?page=0&size=20");
        AtomicLong totalRequests = new AtomicLong();
        AtomicLong errors = new AtomicLong();
        AtomicLong bytesReceived = new AtomicLong();
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>());

        long endAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(durationSec);
        List<Double> cpuSamples = Collections.synchronizedList(new ArrayList<>());

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            // Sample backend CPU every 2s
            executor.submit(() -> {
                while (System.nanoTime() < endAt) {
                    double cpu = fetchProcessCpuPercent(client, baseUrl);
                    if (cpu >= 0) cpuSamples.add(cpu);
                    try { Thread.sleep(2000); } catch (InterruptedException ignored) { break; }
                }
            });

            CountDownLatch done = new CountDownLatch(users);
            for (int i = 0; i < users; i++) {
                executor.submit(() -> {
                    try {
                        // Stagger start across 0..1000ms for realistic traffic
                        Thread.sleep(ThreadLocalRandom.current().nextInt(1000));
                        while (System.nanoTime() < endAt) {
                            long start = System.nanoTime();
                            try {
                                HttpRequest req = HttpRequest.newBuilder(jobsUri)
                                        .header("Authorization", "Bearer " + jwt)
                                        .timeout(Duration.ofSeconds(10))
                                        .GET()
                                        .build();
                                HttpResponse<byte[]> res = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
                                long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                                latencies.add(elapsedMs);
                                totalRequests.incrementAndGet();
                                bytesReceived.addAndGet(res.body().length);
                                if (res.statusCode() != 200) {
                                    errors.incrementAndGet();
                                }
                            } catch (Exception e) {
                                errors.incrementAndGet();
                            }
                            long sleepMs = Math.max(0, 1000 - TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
                            if (sleepMs > 0 && System.nanoTime() < endAt) {
                                Thread.sleep(sleepMs);
                            }
                        }
                    } catch (InterruptedException ignored) {
                    } finally {
                        done.countDown();
                    }
                });
            }
            done.await();
        }

        List<Long> sorted = new ArrayList<>(latencies);
        Collections.sort(sorted);
        double avg = sorted.stream().mapToLong(Long::longValue).average().orElse(0.0);
        long p95 = sorted.isEmpty() ? 0 : sorted.get((int) Math.min(sorted.size() - 1, Math.floor(sorted.size() * 0.95)));
        double rps = totalRequests.get() / (double) durationSec;
        double avgCpu = cpuSamples.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

        return new PollingResult(totalRequests.get(), errors.get(), rps, avg, p95, bytesReceived.get(), avgCpu);
    }

    private static WsResult runWebSocketStomp(
            HttpClient client, String baseUrl, String jwt, int users, int durationSec) throws Exception {
        URI wsUri = URI.create(baseUrl.replaceFirst("^http", "ws") + "/ws");
        AtomicInteger connected = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        AtomicLong bytesReceived = new AtomicLong();
        List<Long> handshakeLatencies = Collections.synchronizedList(new ArrayList<>());
        List<WebSocket> openSockets = Collections.synchronizedList(new ArrayList<>());
        List<Double> cpuSamples = Collections.synchronizedList(new ArrayList<>());

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CountDownLatch connectLatch = new CountDownLatch(users);
            for (int i = 0; i < users; i++) {
                executor.submit(() -> {
                    long start = System.nanoTime();
                    try {
                        WebSocket ws = client.newWebSocketBuilder()
                                .header("Origin", FRONTEND_ORIGIN)
                                .header("Authorization", "Bearer " + jwt)
                                .connectTimeout(Duration.ofSeconds(10))
                                .buildAsync(wsUri, new WebSocket.Listener() {
                                    @Override
                                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                                        bytesReceived.addAndGet(data.length());
                                        webSocket.request(1);
                                        return CompletableFuture.completedFuture(null);
                                    }
                                })
                                .get(10, TimeUnit.SECONDS);

                        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                        handshakeLatencies.add(elapsedMs);
                        openSockets.add(ws);
                        connected.incrementAndGet();

                        // Send STOMP CONNECT & SUBSCRIBE
                        String connectFrame = "CONNECT\naccept-version:1.2\nhost:localhost\n\n\u0000";
                        String subFrame = "SUBSCRIBE\nid:sub-0\ndestination:/user/queue/job-progress\n\n\u0000";
                        ws.sendText(connectFrame, true).join();
                        ws.sendText(subFrame, true).join();
                    } catch (Exception e) {
                        failed.incrementAndGet();
                    } finally {
                        connectLatch.countDown();
                    }
                });
            }
            connectLatch.await(30, TimeUnit.SECONDS);
            System.out.printf("  -> Connected %d/%d WebSocket clients. Holding idle for %ds...%n",
                    connected.get(), users, durationSec);

            // Hold all WS connections open & sample backend CPU
            long endAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(durationSec);
            while (System.nanoTime() < endAt) {
                double cpu = fetchProcessCpuPercent(client, baseUrl);
                if (cpu >= 0) cpuSamples.add(cpu);
                Thread.sleep(2000);
            }
        } finally {
            for (WebSocket ws : openSockets) {
                try {
                    ws.sendClose(WebSocket.NORMAL_CLOSURE, "done");
                } catch (Exception ignored) {
                }
            }
        }

        double avgHandshake = handshakeLatencies.stream().mapToLong(Long::longValue).average().orElse(0.0);
        double avgCpu = cpuSamples.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        return new WsResult(connected.get(), failed.get(), avgHandshake, bytesReceived.get(), avgCpu);
    }

    private static double fetchProcessCpuPercent(HttpClient client, String baseUrl) {
        try {
            HttpResponse<String> res = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/metrics/process.cpu.usage"))
                            .timeout(Duration.ofSeconds(3))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            String body = res.body();
            int idx = body.indexOf("\"value\":");
            if (idx < 0) return -1;
            int start = idx + 8;
            int end = start;
            while (end < body.length() && (Character.isDigit(body.charAt(end)) || body.charAt(end) == '.' || body.charAt(end) == 'E' || body.charAt(end) == '-')) {
                end++;
            }
            return Double.parseDouble(body.substring(start, end)) * 100.0;
        } catch (Exception e) {
            return -1;
        }
    }

    private static String generateHs256Jwt(String secret, Long userId, String email, String role, String tier) throws Exception {
        long nowSec = Instant.now().getEpochSecond();
        long expSec = nowSec + 3600;
        String header = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
        String payload = String.format(
                "{\"jti\":\"%s\",\"sub\":\"%s\",\"userId\":%d,\"role\":\"%s\",\"tier\":\"%s\",\"iat\":%d,\"exp\":%d}",
                UUID.randomUUID(), email, userId, role, tier, nowSec, expSec
        );
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String signingInput = enc.encodeToString(header.getBytes(StandardCharsets.UTF_8)) + "."
                + enc.encodeToString(payload.getBytes(StandardCharsets.UTF_8));

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = enc.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        return signingInput + "." + signature;
    }

    record PollingResult(long totalRequests, long errors, double rps, double avgLatencyMs, long p95LatencyMs, long bytesReceived, double cpuPercent) {}
    record WsResult(int connectedUsers, int failedConnections, double avgHandshakeMs, long bytesReceived, double cpuPercent) {}
}
