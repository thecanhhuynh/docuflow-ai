# DocuFlow AI – Document & AI Job Processing Hub

> **Mục tiêu**: Tự xây dựng và tự gõ từng dòng code một project Full-stack nhỏ gọn nhưng đầy đủ chiều sâu để ôn tập trọn bộ kiến thức từ **Java Core -> OOP -> Collection -> Design Patterns -> JUnit -> Spring Boot & MySQL -> Spring Security/OAuth2 -> ReactJS (`memo`) -> WebSocket -> RabbitMQ -> Docker**, đồng thời **tạo ra số liệu thực tế so sánh Trước & Sau** khi áp dụng `memo`, `WebSocket` và `RabbitMQ`.

---

## 1. Tổng quan bài toán

**DocuFlow AI** là hệ thống cho phép người dùng đăng nhập, nộp các tài liệu/văn bản (CV, Hợp đồng, Hóa đơn) để hệ thống chạy pipeline trích xuất dữ liệu và chấm điểm AI (mô phỏng tác vụ nặng tốn `1.5s – 3s/job` bằng Java, không cần trả phí API ngoài).

### Kiến trúc mục tiêu (Sau khi hoàn thiện)

```mermaid
flowchart LR
    UI["ReactJS UI (memo + STOMP)"] -->|OAuth2 / REST API| API["Spring Boot API (Security + JWT)"]
    API -->|Lưu Job / Report| DB[("MySQL")]
    API -->|202 Accepted - Đẩy Job| EX{"RabbitMQ Exchange"}
    EX -->|Làn ưu tiên| QPro["Queue: ai.jobs.pro"]
    EX -->|Làn thường| QFree["Queue: ai.jobs.free"]
    QPro --> Worker["AI Job Consumer (Template + Strategy)"]
    QFree --> Worker
    Worker -->|Lỗi quá 2 lần| DLQ["Dead Letter Queue: ai.jobs.dlq"]
    Worker -->|Cập nhật DB| DB
    Worker -->|Push tiến độ % real-time| WS["WebSocket (STOMP)"]
    WS --> UI
```

---

## 2. Tech Stack & Bản đồ kiến thức (Từ Cơ bản đến Nâng cao)

| Cấp độ | Công nghệ / Kiến thức | Vai trò cụ thể trong dự án |
| :--- | :--- | :--- |
| **1. Cơ bản** | **Java Core & OOP** | Kế thừa (`AbstractAiProcessor` -> `CvScoringProcessor`, `ContractAuditProcessor`, `InvoiceOcrProcessor`), `Enum`, Custom Exception, Đa luồng (`ExecutorService` viết Load Generator). |
| **2. Cơ bản** | **Collection Framework** | `ConcurrentHashMap` (cache tiến độ nóng & token blacklist), `PriorityQueue` (xếp hạng ưu tiên), `ArrayDeque` (sliding window tính ETA), `Stream API` (thống kê). |
| **3. Cơ bản** | **Design Patterns** | **Template Method** (AI Pipeline 4 bước), **Strategy** (chọn bộ chấm điểm AI), **Factory** (khởi tạo Processor theo `JobType`), **Builder** (tạo DTO/Event). |
| **4. Cơ bản** | **JUnit 5 & Mockito** | Unit Test cho OOP/Patterns/Collection, Service Test với Mockito, Controller Test (`@WebMvcTest`), Security Test (`@WithMockUser`), Integration Test cho RabbitMQ. |
| **5. Trung bình** | **Spring Boot & MySQL** | IoC/DI, Spring Data JPA, `@Transactional`, Validation (`@Valid`), Global Exception Handling (`@RestControllerAdvice`), Spring Actuator (đo metrics CPU/Thread). |
| **6. Trung bình** | **Spring Security & OAuth2** | OAuth2 Login (Google/GitHub), phân quyền `USER` (`FREE` / `PRO`) & `ADMIN`, Logout chuẩn (xóa cookie/session + đưa token vào blacklist). |
| **7. Trung bình** | **ReactJS & `memo`** | Giao diện nộp tài liệu, Live Job Board 30–50 `<JobCard />`, tối ưu re-render bằng `React.memo`, `useCallback`, `useMemo` kèm bộ đếm `renderCount`. |
| **8. Nâng cao** | **WebSocket (STOMP)** | Đẩy tiến độ job `0% -> 30% -> 70% -> 100%` về đúng user (`/user/queue/jobs`) và số liệu tổng cho Admin (`/topic/admin-stats`). |
| **9. Nâng cao** | **RabbitMQ** | Xử lý bất đồng bộ (Async), tách làn `PRO` vs `FREE`, Retry tự động & Dead Letter Queue (`ai.jobs.dlq`) cho job lỗi. |
| **10. Nâng cao** | **Docker & Compose** | Container hóa MySQL, RabbitMQ, Spring Boot (multi-stage build), React (Nginx); giới hạn CPU/RAM để tạo môi trường benchmark chuẩn xác. |

---

## 3. Thiết kế Cơ sở dữ liệu (MySQL) & Cấu trúc thư mục

### 3.1. Các bảng chính trong MySQL

* **`users`**: `id`, `email`, `full_name`, `provider` (`GOOGLE`/`GITHUB`), `role` (`USER`/`ADMIN`), `tier` (`FREE`/`PRO`), `daily_quota_used`, `created_at`.
* **`ai_jobs`**: `id`, `user_id` (FK), `file_name`, `job_type` (`CV_SCORING`/`CONTRACT_AUDIT`/`INVOICE_OCR`), `status` (`QUEUED`/`EXTRACTING`/`ANALYZING`/`COMPLETED`/`FAILED`), `progress` (`0–100`), `processing_time_ms`, `error_message`, `created_at`, `completed_at`.
* **`job_reports`**: `id`, `job_id` (FK, unique), `score` (`0–100`), `summary`, `extracted_json`, `created_at`.

### 3.2. Cấu trúc thư mục gợi ý

```text
docuflow-ai/
├── docker-compose.yml
├── backend/                          # Spring Boot (Java 17/21, Maven hoặc Gradle)
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/docuflow/
│       │   ├── config/               # Security, OAuth2, WebSocket, RabbitMQ config
│       │   ├── controller/           # AuthController, JobController, AdminController
│       │   ├── domain/
│       │   │   ├── entity/           # User, AiJob, JobReport
│       │   │   ├── enums/            # JobStatus, JobType, UserTier, Role
│       │   │   └── exception/        # QuotaExceededException, AiInferenceTimeoutException...
│       │   ├── engine/               # OOP + Design Patterns (Core AI Pipeline)
│       │   │   ├── AbstractAiProcessor.java   # Template Method
│       │   │   ├── CvScoringProcessor.java
│       │   │   ├── ContractAuditProcessor.java
│       │   │   ├── InvoiceOcrProcessor.java
│       │   │   ├── ProcessorFactory.java      # Factory Pattern
│       │   │   └── strategy/                  # Strategy Pattern (MockFast/MockHeavy)
│       │   ├── cache/                # ConcurrentHashMap, ArrayDeque (ETA), TokenBlacklist
│       │   ├── messaging/            # RabbitMQ Producer, Pro/Free Consumer, DLQ Handler
│       │   ├── repository/           # Spring Data JPA Repositories
│       │   ├── service/              # JobService, AuthService, StatsService
│       │   └── benchmark/            # ExecutorService Load Generator (tự chạy test tải)
│       └── test/java/com/docuflow/   # JUnit 5 + Mockito + Spring Boot Test
└── frontend/                         # ReactJS (Vite)
    ├── Dockerfile
    └── src/
        ├── api/                      # Axios client + interceptors
        ├── components/               # JobCard (React.memo), UploadForm, MetricsPanel
        ├── hooks/                    # useJobPolling (trước), useJobSocket (sau)
        └── pages/                    # LoginPage, DashboardPage, AdminDlqPage
```

---

## 4. Lộ trình tự code từ Cơ bản đến Nâng cao (7 Giai đoạn)

> **Mẹo hay**: Sau mỗi giai đoạn lớn, hãy tạo một **Git Tag** (ví dụ `v1-core-junit`, `v2-sync-polling`, `v3-websocket-memo`, `v4-rabbitmq-docker`) để dễ dàng chuyển đổi và đối chiếu số liệu.

### Giai đoạn 1 (Cơ bản): Java Core, OOP, Collection, Design Patterns & Unit Test (JUnit 5)
*Mục tiêu: Hoàn thiện lõi xử lý thuần Java sạch sẽ, chưa cần đụng tới HTTP/RabbitMQ.*

- [ ] Định nghĩa các `Enum` (`JobStatus`, `JobType`, `UserTier`) và Custom Exceptions.
- [ ] Áp dụng **Template Method** trong `AbstractAiProcessor`: định nghĩa luồng cố định `validate() -> extractText() -> analyze() -> buildReport()`.
- [ ] Tạo 3 subclass kế thừa (`CvScoringProcessor`, `ContractAuditProcessor`, `InvoiceOcrProcessor`), mỗi class có logic chấm điểm & thời gian mô phỏng khác nhau.
- [ ] Áp dụng **Strategy Pattern** (`AiScoringStrategy`: `FastRuleStrategy`, `HeavyLlmMockStrategy`) và **Factory Pattern** (`ProcessorFactory`).
- [ ] Viết các cấu trúc dữ liệu với **Collection Framework**:
  - `EtaCalculator` dùng `ArrayDeque<Long>` (sliding window 20 job gần nhất) để tính thời gian chờ ước tính.
  - `InMemoryJobTracker` dùng `ConcurrentHashMap<String, Integer>` lưu tiến độ `%` an toàn đa luồng.
  - `JobPriorityBuffer` dùng `PriorityQueue<AiJob>` xếp ưu tiên `PRO` trước `FREE`.
  - Dùng `Stream API` viết hàm thống kê điểm trung bình & số lượng theo từng `JobType`.
- [ ] **JUnit 5 (Unit Test)**:
  - Viết test kiểm tra từng `Processor` (happy path + exception).
  - Test `ProcessorFactory` trả về đúng loại class.
  - Test `EtaCalculator` khi quá 20 phần tử và `PriorityQueue` sắp xếp đúng thứ tự `PRO` -> `FREE`.

---

### Giai đoạn 2 (Cơ bản -> Trung bình): Spring Boot, MySQL & REST API (Chế độ Sync)
*Mục tiêu: Đưa hệ thống lên Web API chuẩn chỉnh, kết nối MySQL và viết test theo tầng.*

- [ ] Dựng MySQL 8 bằng `docker-compose.yml` (chỉ mới có service `mysql`).
- [ ] Cấu hình Spring Data JPA, tạo Entity (`User`, `AiJob`, `JobReport`) và Repository.
- [ ] Viết `JobService` ở **chế độ Đồng bộ (Sync)**: `POST /api/jobs` lưu DB -> chạy luôn `AbstractAiProcessor` (giả lập `Thread.sleep(1500)`) -> lưu `JobReport` -> trả `200 OK`.
- [ ] Thêm `@Valid` cho Request DTO và `@RestControllerAdvice` xử lý lỗi tập trung (trả JSON lỗi đồng nhất).
- [ ] Bật **Spring Boot Actuator** (`/actuator/metrics`, `/actuator/health`) để theo dõi Thread/CPU/HTTP.
- [ ] **JUnit 5 + Mockito + Spring Boot Test**:
  - Unit test `JobService` bằng `@ExtendWith(MockitoExtension.class)` (mock Repository & Factory).
  - Test `JobController` bằng `@WebMvcTest` (kiểm tra status 200/400/404 và JSON trả về).
  - Test query Repository bằng `@DataJpaTest` (dùng H2 in-memory hoặc MySQL test).

---

### Giai đoạn 3 (Trung bình): Spring Security & OAuth2 (Login / Logout)
*Mục tiêu: Bảo vệ API, đăng nhập bằng tài khoản thật (Google/GitHub) và xử lý Logout đúng chuẩn.*

- [ ] Tạo OAuth2 App trên Google Cloud Console hoặc GitHub Developer Settings.
- [ ] Cấu hình `SecurityFilterChain`:
  - Public: `/oauth2/**`, `/login/**`, `/actuator/health`.
  - `USER`: `/api/jobs/**` (kiểm tra quyền sở hữu: user A không được xem job của user B).
  - `ADMIN`: `/api/admin/**` (xem toàn bộ job, retry DLQ, xem metrics).
- [ ] Viết `OAuth2SuccessHandler`: tạo/cập nhật user trong MySQL, phát hành JWT (lưu trong `HttpOnly Cookie` hoặc trả về client).
- [ ] Xây dựng **Logout chuẩn**:
  - Xóa `HttpOnly Cookie` / invalidate session.
  - Đưa token vừa logout vào `TokenBlacklistService` (dùng `ConcurrentHashMap<String, Instant>`).
  - Viết `JwtAuthenticationFilter` kiểm tra blacklist trước khi xác thực.
- [ ] **JUnit 5 + `spring-security-test`**:
  - Test truy cập API chưa đăng nhập trả `401 Unauthorized`.
  - Test user thường gọi `/api/admin/**` trả `403 Forbidden` (dùng `@WithMockUser(roles = "USER")`).
  - Test token đã logout gọi lại API bị từ chối `401`.

---

### Giai đoạn 4 (Trung bình): ReactJS Cơ bản (HTTP Polling) & Tối ưu `memo`
*Mục tiêu: Có giao diện trực quan và tạo số liệu so sánh đầu tiên về React re-render.*

- [ ] Khởi tạo project ReactJS (Vite), cấu hình trang Login (nút "Sign in with Google/GitHub") và nút Logout.
- [ ] Tạo màn hình **Dashboard**:
  - Form nộp tài liệu (chọn loại phân tích, nhập nội dung hoặc upload file text/PDF nhỏ).
  - Nút **"Tạo nhanh 30 Job mẫu"** để dễ quan sát danh sách nhiều card.
  - Danh sách `<JobCard />` hiển thị tên file, trạng thái, thanh progress `%`.
- [ ] Viết hook `useJobPolling`: dùng `setInterval` gọi `GET /api/jobs` mỗi **1 giây**.
- [ ] **Thí nghiệm tối ưu React (`memo`)**:
  - Gắn 1 ref đếm số lần render (`renders: X`) hiển thị ở góc mỗi `<JobCard />`.
  - Ghi nhận số lần re-render khi chưa tối ưu.
  - Áp dụng `React.memo` cho `<JobCard />`, `useCallback` cho các hàm sự kiện (`onViewReport`, `onDelete`), `useMemo` cho bộ lọc trạng thái & tính ETA trung bình.
  - Ghi nhận lại số lần re-render sau khi tối ưu.
- [ ] 👉 **Gắn Tag `v2-sync-polling` và đo số liệu Mốc 1 (HTTP Polling + Sync).**

---

### Giai đoạn 5 (Nâng cao): WebSocket (STOMP) – So sánh Trước & Sau Polling
*Mục tiêu: Loại bỏ HTTP Polling lãng phí, đẩy tiến độ `%` theo thời gian thực.*

- [ ] Thêm `spring-boot-starter-websocket`, cấu hình STOMP Endpoint (`/ws`) có xác thực user (gắn Principal từ Security/JWT vào WebSocket session).
- [ ] Trong quá trình chạy `AbstractAiProcessor`, gửi event tiến độ qua `SimpMessagingTemplate`:
  - `0% QUEUED` -> `30% EXTRACTING` -> `70% ANALYZING` -> `100% COMPLETED`.
  - Gửi riêng cho chủ sở hữu job (`/user/queue/job-progress`).
  - Broadcast số lượng job đang chạy lên màn hình Admin (`/topic/admin-stats`).
- [ ] Trên ReactJS, thay `useJobPolling` bằng `useJobSocket` (`@stomp/stompjs`).
- [ ] 👉 **Gắn Tag `v3-websocket-memo` và đo số liệu Thí nghiệm A (Polling vs WebSocket).**

---

### Giai đoạn 6 (Nâng cao): RabbitMQ (Priority Queues & DLQ) – So sánh Trước & Sau Sync
*Mục tiêu: Giải quyết nghẽn cổ chai khi nhiều người nộp tài liệu cùng lúc.*

- [ ] Thêm service `rabbitmq:3-management` vào `docker-compose.yml` (mở Management UI tại port `15672`).
- [ ] Khai báo Topology trong `RabbitMqConfig`:
  - Direct Exchange: `ai.jobs.exchange`
  - Queue `ai.jobs.pro` (routing key `job.pro`, concurrency cao hơn, ví dụ `3-6` consumer).
  - Queue `ai.jobs.free` (routing key `job.free`, concurrency thấp hơn, ví dụ `1-2` consumer).
  - Dead Letter Exchange (`ai.jobs.dlx`) & Dead Letter Queue (`ai.jobs.dlq`).
- [ ] Chuyển `POST /api/jobs` sang **chế độ Async**:
  - Chỉ validate + lưu DB trạng thái `QUEUED` -> gửi message vào RabbitMQ -> trả ngay **`202 Accepted`** kèm `jobId`.
  - Consumer đọc message -> chạy `AbstractAiProcessor` -> đẩy tiến độ qua WebSocket -> lưu `JobReport`.
  - Giả lập 5–10% job gặp `AiInferenceTimeoutException` -> cấu hình retry 2 lần -> nếu vẫn lỗi sẽ tự rơi vào `ai.jobs.dlq`.
- [ ] Làm màn hình Admin xem danh sách job trong DLQ và nút **Re-queue** đẩy ngược lại vào queue xử lý.
- [ ] **JUnit 5 (Integration / Messaging Test)**:
  - Test Producer gửi đúng routing key (`job.pro` cho user PRO, `job.free` cho user FREE).
  - Test Consumer xử lý thành công cập nhật DB thành `COMPLETED`, và khi throw exception sẽ đẩy vào DLQ.
- [ ] 👉 **Gắn Tag `v4-rabbitmq` và đo số liệu Thí nghiệm B (Sync vs RabbitMQ).**

---

### Giai đoạn 7 (Nâng cao): Dockerize toàn bộ & Viết báo cáo Benchmark
*Mục tiêu: Chạy toàn bộ hệ thống bằng 1 lệnh duy nhất trên môi trường giới hạn tài nguyên chuẩn.*

- [ ] Viết **Multi-stage `Dockerfile`** cho Backend (stage 1: Maven/Gradle build `.jar`; stage 2: `eclipse-temurin:17-jre-alpine` chạy nhẹ).
- [ ] Viết **Multi-stage `Dockerfile`** cho Frontend (stage 1: Node build Vite; stage 2: `nginx:alpine` serve static + reverse proxy `/api` và `/ws`).
- [ ] Hoàn thiện `docker-compose.yml` gồm 4 service: `mysql`, `rabbitmq`, `backend`, `frontend`.
  - Cấu hình `healthcheck` cho `mysql` và `rabbitmq` để `backend` chờ sẵn sàng mới khởi động.
  - Giới hạn tài nguyên cho `backend` (ví dụ `cpus: '1.0'`, `mem_limit: 512m`) và hạ `server.tomcat.threads.max: 20` khi chạy benchmark để thấy rõ điểm nghẽn trên máy cá nhân.
- [ ] Chạy lại toàn bộ kịch bản đo và ghi kết quả vào bảng dưới đây.

---

### Bonus 1 (Nâng cao – Sau Giai đoạn 7): Transactional Outbox Pattern (Chống Dual-Write)
*Mục tiêu: Triệt tiêu triệt để bài toán Dual-Write (MySQL lưu `QUEUED` thành công nhưng RabbitMQ mất mạng/lỗi khi `publish()` khiến job bị kẹt vĩnh viễn).*

- [ ] Tạo Flyway migration `V2__add_outbox_events.sql` tạo bảng `outbox_events` (`id`, `aggregate_id`, `routing_key`, `payload` JSON, `published` BOOLEAN DEFAULT FALSE, `created_at`, `published_at`, index trên `(published, created_at)`).
- [ ] Tạo Entity `OutboxEvent` & `OutboxEventRepository`.
- [ ] Cập nhật `JobService.createJobAsync` & `requeueFailedJob`:
  - Gắn lại `@Transactional` để `INSERT ai_jobs` và `INSERT outbox_events` (`published = false`) chạy **trong cùng 1 ACID transaction** của MySQL (không gọi trực tiếp `jobQueueProducer.publish(...)` trong API thread).
- [ ] Viết `OutboxRelayScheduler` (`@Scheduled(fixedDelay = 500)`):
  - Quét các bản ghi `published = false` (giới hạn batch, ví dụ 50 dòng/lần), đẩy lên RabbitMQ qua `JobQueueProducer`.
  - Đẩy thành công mới cập nhật `published = true` và `published_at = Instant.now()`; nếu RabbitMQ đang lỗi thì giữ nguyên `published = false` để tự động thử lại ở chu kỳ sau.
- [ ] **JUnit 5 Test**:
  - Test khi `OutboxRelayScheduler` gặp lỗi RabbitMQ thì không đánh dấu `published = true`, lần chạy sau khi RabbitMQ phục hồi sẽ gửi thành công.
  - Kết hợp Idempotency ở `AiJobWorkerService` đảm bảo *at-least-once delivery* không xử lý trùng job.

---

### Bonus 2 (Nâng cao – Sau Giai đoạn 7): Tích hợp Real LLM API (Gemini / Groq / Ollama)
*Mục tiêu: Minh họa sức mạnh của Strategy Pattern — cắm AI thật vào `AbstractAiProcessor` mà không phải sửa Controller, Service, WebSocket hay RabbitMQ.*

- [ ] Lấy Free API Key từ **Google AI Studio (`gemini-2.5-flash`)** hoặc **Groq (`llama-3.3-70b-versatile`)** (hoặc chạy **Ollama** local), khai báo biến môi trường trong `.env` (`AI_PROVIDER`, `GEMINI_API_KEY` / `GROQ_API_KEY`).
- [ ] Tạo `GeminiScoringStrategy` (hoặc `OpenAiCompatibleScoringStrategy`) `implements AiScoringStrategy`, dùng Spring `RestClient` gọi API với **JSON Structured Output** để trả đúng `score` (`0–100`), `summary`, `extractedJson`.
- [ ] Xử lý lỗi mạng / HTTP `429` / `5xx` / timeout -> wrap thành `AiInferenceTimeoutException` để tự động kích hoạt cơ chế **Retry + DLQ** của RabbitMQ.
- [ ] Cấu hình chọn Strategy qua `application.yaml` (`app.ai.provider: mock | gemini | groq | ollama`) bằng `@ConditionalOnProperty`, mặc định giữ `mock` cho JUnit Test và Benchmark tải lớn (tránh dính rate-limit của free tier).
- [ ] **JUnit 5 Test**: dùng `MockRestServiceServer` test parse JSON thành công và test HTTP `429`/`504` ném đúng `AiInferenceTimeoutException`.

---

## 5. Kịch bản đo & Mẫu bảng ghi nhận số liệu Benchmark

> Bạn có thể viết 1 class Java dùng `ExecutorService` (ngay trong package `benchmark`) hoặc dùng **k6 / JMeter** để chạy cùng 1 kịch bản cho cả bản Trước và bản Sau.

### Bảng 1: Tối ưu Frontend – Trước vs Sau `React.memo` / `useMemo`
*Kịch bản: Mở Dashboard có 50 `<JobCard />`, cập nhật tiến độ cho 1 job đi qua 4 bước (`0% -> 30% -> 70% -> 100%`).*

| Chỉ số đo | Trước (`Không dùng memo`) | Sau (`React.memo + useCallback + useMemo`) | Mức cải thiện |
| :--- | :---: | :---: | :---: |
| Tổng số lần re-render của các `<JobCard />` | *(vd: 200 lần)* | *(vd: 4 lần)* | |
| Thời gian render trung bình (React DevTools Profiler) | ms | ms | |

---

### Bảng 2: Thí nghiệm A – Trước vs Sau WebSocket (HTTP Polling vs WebSocket)
*Kịch bản: Mở 10 tab trình duyệt theo dõi 50 job chạy trong 60 giây (Polling 1s/lần).*

| Chỉ số đo | Trước (`HTTP Polling 1s`) | Sau (`WebSocket STOMP`) | Mức cải thiện |
| :--- | :---: | :---: | :---: |
| Tổng số HTTP Request / 60 giây | | | |
| Lưu lượng mạng tải xuống (Chrome DevTools Network) | KB | KB | |
| Độ trễ cập nhật tiến độ lên UI (Latency) | ms | ms | |

---

### Bảng 3: Thí nghiệm B – Trước vs Sau RabbitMQ (Sync vs Async)
*Kịch bản: Giả lập mỗi job AI tốn `1500ms`, Tomcat `max-threads: 20`, container Backend `1 CPU / 512MB RAM`. Bắn đồng thời **150 request `POST /api/jobs`**.*

| Chỉ số đo | Trước (`Sync - Không RabbitMQ`) | Sau (`Async - Có RabbitMQ`) | Mức cải thiện |
| :--- | :---: | :---: | :---: |
| API Response Time – Trung bình (Avg) | ms | ms | |
| API Response Time – P95 / P99 | ms | ms | |
| Thông lượng tiếp nhận (Throughput - req/s) | req/s | req/s | |
| Tỷ lệ lỗi / Timeout (%) | % | % | |
| Thời gian chờ hoàn tất 1 job `PRO` khi đang có 100 job `FREE` | ms | ms | |

---

## 6. Ghi chú nhỏ khi tự gõ từng chữ

1. **Không vội cài tất cả thư viện ngay từ đầu**: Chỉ thêm dependency vào `pom.xml` / `build.gradle` khi bắt đầu giai đoạn đó (Giai đoạn 1 chưa cần WebSocket hay RabbitMQ).
2. **Giữ chế độ cấu hình bằng flag**: Bạn có thể tạo biến `app.mode.async-enabled=false/true` trong `application.yml` để bật/tắt RabbitMQ ngay trên cùng 1 codebase khi chạy benchmark.
3. **Viết JUnit song song với code**: Đừng để cuối dự án mới viết test — hoàn thành xong class nào ở Giai đoạn 1–3 thì viết test ngay cho class đó.
