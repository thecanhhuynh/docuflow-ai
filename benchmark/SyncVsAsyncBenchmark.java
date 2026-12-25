import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 Benchmark #2: Sync (ASYNC_ENABLED=false) vs RabbitMQ Async (ASYNC_ENABLED=true).
 *
 * Covers 3 Case Studies from RABBITMQ_CASE_STUDIES.md:
 *  - Case Study 1: Traffic Spike (N concurrent POST /api/jobs -> Avg/P95/P99, Throughput, Error %)
 *  - Case Study 2: Priority Isolation (100 FREE jobs flooding vs 1 PRO job end-to-end completion time)
 *  - Case Study 3: Cascade Failure Isolation (GET /api/jobs latency during heavy POST spike)
 *
 * Usage:
 *   java benchmark/SyncVsAsyncBenchmark.java <modeLabel> <freeUserId> <proUserId> [spikeRequests=150] [freeFlood=100] [baseUrl=http://localhost:8080] [payloadChars=130]
 */
public class SyncVsAsyncBenchmark {

    private static final String DEFAULT_JWT_SECRET = "docuflow-ai-super-secret-jwt-key-minimum-32-chars!";
    private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern STATUS_PATTERN = Pattern.compile("\"status\"\\s*:\\s*\"([^\"]+)\"");

    private static final String BASE_TEXT =
            "Senior Java 21 Spring Boot 4 Microservices RabbitMQ MySQL Docker Kubernetes ReactJS fullstack engineer with 6 years experience. ";

    private static String buildSampleBody(int targetChars) {
        int safeLen = Math.max(20, Math.min(50_000, targetChars));
        StringBuilder sb = new StringBuilder(safeLen);
        while (sb.length() < safeLen) {
            sb.append(BASE_TEXT);
        }
        String rawContent = sb.substring(0, safeLen);
        return "{\"fileName\":\"benchmark_cv.pdf\",\"rawContent\":\"" + rawContent + "\",\"jobType\":\"CV_SCORING\"}";
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Usage: java benchmark/SyncVsAsyncBenchmark.java <modeLabel> <freeUserId> <proUserId> [spikeRequests=150] [freeFlood=100] [baseUrl=http://localhost:8080] [payloadChars=130]");
            return;
        }
        String modeLabel = args[0];
        long freeUserId = Long.parseLong(args[1]);
        long proUserId = Long.parseLong(args[2]);
        int spikeRequests = args.length >= 4 ? Integer.parseInt(args[3]) : 150;
        int freeFloodCount = args.length >= 5 ? Integer.parseInt(args[4]) : 100;
        String baseUrl = args.length >= 6 ? args[5] : "http://localhost:8080";
        int payloadChars = args.length >= 7 ? Integer.parseInt(args[6]) : 130;
        String sampleBody = buildSampleBody(payloadChars);
        String jwtSecret = System.getenv().getOrDefault("JWT_SECRET", DEFAULT_JWT_SECRET);

        String freeJwt = generateHs256Jwt(jwtSecret, freeUserId, "bench-free@docuflow.ai", "USER", "FREE");
        String proJwt = generateHs256Jwt(jwtSecret, proUserId, "bench-pro@docuflow.ai", "USER", "PRO");

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .build();

        HttpResponse<String> health = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        if (health.statusCode() != 200) {
            System.err.println("Backend is not healthy! Status: " + health.statusCode());
            return;
        }

        System.out.println("======================================================================");
        System.out.printf("  DocuFlow AI Benchmark #2 [%s]%n", modeLabel);
        System.out.printf("  Target: %s | Spike: %d reqs | Priority Flood: %d FREE + 1 PRO | Payload: %,d chars%n",
                baseUrl, spikeRequests, freeFloodCount, payloadChars);
        System.out.println("======================================================================");

        // Case Study 2 FIRST so PRO queue is clean
        System.out.printf("%n[1/2] Case Study 2 – Priority Isolation (%d FREE jobs + 1 PRO job)...%n", freeFloodCount);
        PriorityResult priorityResult = runPriorityIsolation(client, baseUrl, freeJwt, proJwt, freeFloodCount, sampleBody);
        System.out.printf("      -> PRO job status: %s | HTTP status: %d | End-to-End time: %d ms (submit: %d ms)%n",
                priorityResult.finalStatus, priorityResult.httpStatus, priorityResult.endToEndMs, priorityResult.submitMs);

        // Brief cooldown
        Thread.sleep(2000);

        // Case Study 1 + 3: Traffic Spike + Concurrent GET /api/jobs probe
        System.out.printf("%n[2/2] Case Study 1 & 3 – Traffic Spike (%d concurrent POST /api/jobs + GET /api/jobs probes)...%n", spikeRequests);
        SpikeResult spikeResult = runTrafficSpike(client, baseUrl, freeJwt, proJwt, spikeRequests, sampleBody);

        // Print Summary Table
        System.out.println("\n==================== BENCHMARK #2 SUMMARY [" + modeLabel + "] ====================");
        System.out.printf("%-46s | %-20s%n", "Metric", "Measured Value");
        System.out.println("-----------------------------------------------+---------------------");
        System.out.printf("%-46s | %d / %d (%.1f%% err)%n",
                "POST /api/jobs Success / Total", spikeResult.successCount, spikeRequests, spikeResult.errorRatePercent);
        System.out.printf("%-46s | %.1f ms%n", "POST /api/jobs Avg Latency", spikeResult.avgLatencyMs);
        System.out.printf("%-46s | %d ms%n", "POST /api/jobs P95 Latency", spikeResult.p95LatencyMs);
        System.out.printf("%-46s | %d ms%n", "POST /api/jobs P99 Latency", spikeResult.p99LatencyMs);
        System.out.printf("%-46s | %d ms%n", "POST /api/jobs Max Latency", spikeResult.maxLatencyMs);
        System.out.printf("%-46s | %.2f req/s (%.2fs)%n",
                "POST /api/jobs Throughput", spikeResult.throughputRps, spikeResult.wallSeconds);
        System.out.printf("%-46s | %.1f ms (P95: %d ms, %d err)%n",
                "GET /api/jobs During Spike (Case Study 3)", spikeResult.getAvgMs, spikeResult.getP95Ms, spikeResult.getErrors);
        System.out.printf("%-46s | %d ms (%s)%n",
                "1 PRO Job E2E Under " + freeFloodCount + " FREE Flood (CS 2)",
                priorityResult.endToEndMs, priorityResult.finalStatus);
        System.out.println("========================================================================\n");
    }

    private static PriorityResult runPriorityIsolation(
            HttpClient client, String baseUrl, String freeJwt, String proJwt, int freeFloodCount, String sampleBody) throws Exception {
        URI createUri = URI.create(baseUrl + "/api/jobs");
        CountDownLatch floodDone = new CountDownLatch(freeFloodCount);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            // Fire N FREE jobs concurrently
            for (int i = 0; i < freeFloodCount; i++) {
                executor.submit(() -> {
                    try {
                        HttpRequest req = HttpRequest.newBuilder(createUri)
                                .header("Cookie", "DOCUFLOW_TOKEN=" + freeJwt)
                                .header("Content-Type", "application/json")
                                .timeout(Duration.ofSeconds(30))
                                .POST(HttpRequest.BodyPublishers.ofString(sampleBody))
                                .build();
                        client.send(req, HttpResponse.BodyHandlers.discarding());
                    } catch (Exception ignored) {
                    } finally {
                        floodDone.countDown();
                    }
                });
            }

            // Wait 500ms so FREE traffic saturates Tomcat/DB (Sync) or fills ai.jobs.free (Async)
            Thread.sleep(500);

            long proStartNs = System.nanoTime();
            HttpRequest proReq = HttpRequest.newBuilder(createUri)
                    .header("Cookie", "DOCUFLOW_TOKEN=" + proJwt)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(60))
                    .POST(HttpRequest.BodyPublishers.ofString(sampleBody))
                    .build();

            int httpStatus;
            String body;
            try {
                HttpResponse<String> proRes = client.send(proReq, HttpResponse.BodyHandlers.ofString());
                httpStatus = proRes.statusCode();
                body = proRes.body();
            } catch (Exception e) {
                long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - proStartNs);
                floodDone.await(90, TimeUnit.SECONDS);
                return new PriorityResult(-1, "TIMEOUT/ERROR", elapsedMs, elapsedMs);
            }

            long submitMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - proStartNs);
            String jobId = extractMatch(ID_PATTERN, body);
            String status = extractMatch(STATUS_PATTERN, body);

            // In Async mode (202 Accepted), poll GET /api/jobs/{id} until COMPLETED or FAILED
            if (httpStatus == 202 && jobId != null) {
                URI detailUri = URI.create(baseUrl + "/api/jobs/" + jobId);
                long deadlineNs = proStartNs + TimeUnit.SECONDS.toNanos(60);
                while (System.nanoTime() < deadlineNs) {
                    if ("COMPLETED".equals(status) || "FAILED".equals(status)) {
                        break;
                    }
                    Thread.sleep(100);
                    try {
                        HttpRequest pollReq = HttpRequest.newBuilder(detailUri)
                                .header("Cookie", "DOCUFLOW_TOKEN=" + proJwt)
                                .timeout(Duration.ofSeconds(5))
                                .GET()
                                .build();
                        HttpResponse<String> pollRes = client.send(pollReq, HttpResponse.BodyHandlers.ofString());
                        if (pollRes.statusCode() == 200) {
                            String polledStatus = extractMatch(STATUS_PATTERN, pollRes.body());
                            if (polledStatus != null) {
                                status = polledStatus;
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
            }

            long endToEndMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - proStartNs);

            // Wait for flood HTTP requests to settle before starting next phase
            floodDone.await(90, TimeUnit.SECONDS);
            return new PriorityResult(httpStatus, status != null ? status : "UNKNOWN", submitMs, endToEndMs);
        }
    }

    private static SpikeResult runTrafficSpike(
            HttpClient client, String baseUrl, String freeJwt, String proJwt, int totalRequests, String sampleBody) throws Exception {
        URI createUri = URI.create(baseUrl + "/api/jobs");
        URI listUri = URI.create(baseUrl + "/api/jobs?page=0&size=20");

        List<Long> postLatencies = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger errorCount = new AtomicInteger();

        List<Long> getLatencies = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger getErrors = new AtomicInteger();
        AtomicBoolean spikeRunning = new AtomicBoolean(true);

        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(totalRequests);

        long wallStartNs;
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            // Spawn N concurrent POST /api/jobs workers
            for (int i = 0; i < totalRequests; i++) {
                executor.submit(() -> {
                    try {
                        startGate.await();
                        long t0 = System.nanoTime();
                        HttpRequest req = HttpRequest.newBuilder(createUri)
                                .header("Cookie", "DOCUFLOW_TOKEN=" + freeJwt)
                                .header("Content-Type", "application/json")
                                .timeout(Duration.ofSeconds(30))
                                .POST(HttpRequest.BodyPublishers.ofString(sampleBody))
                                .build();
                        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
                        long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0);
                        postLatencies.add(ms);
                        if (res.statusCode() == 200 || res.statusCode() == 202) {
                            successCount.incrementAndGet();
                        } else {
                            errorCount.incrementAndGet();
                        }
                    } catch (Exception e) {
                        errorCount.incrementAndGet();
                    } finally {
                        done.countDown();
                    }
                });
            }

            // Concurrent lightweight GET /api/jobs probe (Case Study 3)
            executor.submit(() -> {
                try {
                    startGate.await();
                    Thread.sleep(150);
                    int probes = 0;
                    while (spikeRunning.get() && probes < 25) {
                        probes++;
                        long t0 = System.nanoTime();
                        try {
                            HttpRequest req = HttpRequest.newBuilder(listUri)
                                    .header("Cookie", "DOCUFLOW_TOKEN=" + proJwt)
                                    .timeout(Duration.ofSeconds(15))
                                    .GET()
                                    .build();
                            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
                            long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0);
                            if (res.statusCode() == 200) {
                                getLatencies.add(ms);
                            } else {
                                getErrors.incrementAndGet();
                            }
                        } catch (Exception e) {
                            getErrors.incrementAndGet();
                        }
                        Thread.sleep(200);
                    }
                } catch (InterruptedException ignored) {
                }
            });

            wallStartNs = System.nanoTime();
            startGate.countDown();
            done.await(120, TimeUnit.SECONDS);
            spikeRunning.set(false);
        }

        double wallSeconds = (System.nanoTime() - wallStartNs) / 1_000_000_000.0;
        double throughput = successCount.get() / Math.max(wallSeconds, 0.001);
        double errorRate = (errorCount.get() * 100.0) / totalRequests;

        double avg = postLatencies.stream().mapToLong(Long::longValue).average().orElse(0.0);
        long p95 = percentile(postLatencies, 0.95);
        long p99 = percentile(postLatencies, 0.99);
        long max = postLatencies.stream().mapToLong(Long::longValue).max().orElse(0L);

        double getAvg = getLatencies.stream().mapToLong(Long::longValue).average().orElse(0.0);
        long getP95 = percentile(getLatencies, 0.95);

        return new SpikeResult(
                successCount.get(), errorCount.get(), errorRate,
                avg, p95, p99, max, throughput, wallSeconds,
                getAvg, getP95, getErrors.get()
        );
    }

    private static long percentile(List<Long> values, double p) {
        if (values.isEmpty()) return 0;
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int idx = Math.min(sorted.size() - 1, (int) Math.ceil(sorted.size() * p) - 1);
        return sorted.get(Math.max(0, idx));
    }

    private static String extractMatch(Pattern pattern, String text) {
        if (text == null) return null;
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group(1) : null;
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

    record PriorityResult(int httpStatus, String finalStatus, long submitMs, long endToEndMs) {}
    record SpikeResult(
            int successCount, int errorCount, double errorRatePercent,
            double avgLatencyMs, long p95LatencyMs, long p99LatencyMs, long maxLatencyMs,
            double throughputRps, double wallSeconds,
            double getAvgMs, long getP95Ms, int getErrors) {}
}
