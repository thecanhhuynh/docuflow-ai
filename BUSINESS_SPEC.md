# DocuFlow AI – Tài liệu Đặc tả Nghiệp vụ (Business Specification)

> Tài liệu này định nghĩa rõ **nghiệp vụ, quy tắc hệ thống (Business Rules), vòng đời dữ liệu, thiết kế Database-First (MySQL) và hợp đồng API** cho dự án **DocuFlow AI**. Mọi code Backend (Java/Spring Boot) và Frontend (ReactJS) sẽ bám sát tài liệu này.

---

## 1. Tổng quan bài toán & Vai trò người dùng (Actors)

**DocuFlow AI** là hệ thống tiếp nhận tài liệu văn bản (CV, Hợp đồng, Hóa đơn), đưa qua pipeline phân tích & chấm điểm AI mô phỏng, theo dõi tiến độ theo thời gian thực và trả về báo cáo phân tích có cấu trúc.

### 1.1. Các vai trò (Roles) & Gói dịch vụ (Tiers)

| Vai trò | Gói (Tier) | Quyền hạn chính |
| :--- | :--- | :--- |
| **Guest** (Chưa đăng nhập) | — | Chỉ được truy cập trang Login, đăng nhập OAuth2 (Google/GitHub) và kiểm tra `/actuator/health`. |
| **User** (`ROLE_USER`) | `FREE` | Nộp tối đa **5 job/ngày**, chỉ xem/xóa job của chính mình, chạy trên làn xử lý thường (`ai.jobs.free`). |
| **User** (`ROLE_USER`) | `PRO` | Nộp tối đa **100 job/ngày**, chỉ xem/xóa job của chính mình, chạy trên làn ưu tiên (`ai.jobs.pro`), có thể chọn chiến lược chấm điểm chuyên sâu. |
| **Admin** (`ROLE_ADMIN`) | `PRO` | Toàn quyền xem danh sách job toàn hệ thống, xem thống kê real-time, xem danh sách job lỗi trong DLQ và **Re-queue** job lỗi. |

---

## 2. Quy tắc nghiệp vụ cốt lõi (Business Rules)

### BR-01: Xác thực, Phân quyền & Logout
1. Người dùng đăng nhập qua **OAuth2 (Google hoặc GitHub)**.
2. Lần đầu đăng nhập: hệ thống tự động tạo bản ghi trong bảng `users` với `role = USER`, `tier = FREE`, `daily_quota_used = 0`.
3. Các lần đăng nhập sau: cập nhật `full_name` (nếu đổi), giữ nguyên `role` và `tier`.
4. Sau khi xác thực thành công, Backend cấp **JWT** (lưu trong `HttpOnly Cookie`).
5. **Quyền sở hữu (Ownership)**: User thường chỉ được xem chi tiết, xem báo cáo hoặc xóa các `ai_jobs` có `user_id` trùng với chính mình. Truy cập job của người khác trả về `403 Forbidden`.
6. **Logout chuẩn**: Xóa `HttpOnly Cookie` đồng thời đưa JWT hiện tại vào `TokenBlacklist` (kèm thời điểm hết hạn `exp`). Mọi request dùng lại token đã logout phải bị từ chối với `401 Unauthorized`.

### BR-02: Hạn mức sử dụng (Daily Quota)
1. Mỗi user có giới hạn số job nộp trong ngày:
   - `FREE`: tối đa **5 jobs/ngày** *(có thể cấu hình trong `application.yaml`, và cho phép bật chế độ benchmark nâng giới hạn khi test tải)*.
   - `PRO`: tối đa **100 jobs/ngày**.
2. Khi user nộp job mới:
   - Nếu `daily_quota_used >= limit` -> từ chối ngay với `QuotaExceededException` (`HTTP 429 Too Many Requests`).
   - Nếu hợp lệ -> tăng `daily_quota_used` lên `1` trong cùng transaction tạo job.
3. Quota được reset về `0` khi sang ngày mới (dựa theo `quota_reset_date` hoặc scheduled task 00:00).

### BR-03: Kiểm tra đầu vào tài liệu (Document Validation)
Khi người dùng nộp tài liệu để tạo Job, hệ thống bắt buộc kiểm tra:
1. `fileName`: Không được rỗng/blank, tối đa `255` ký tự, đuôi file hợp lệ (`.txt`, `.pdf`, `.docx`, `.md`, `.json`).
2. `rawContent`: Không được rỗng/blank, độ dài từ `20` đến `50,000` ký tự.
3. `jobType`: Bắt buộc là một trong 3 giá trị: `CV_SCORING`, `CONTRACT_AUDIT`, `INVOICE_OCR`.
4. Nếu vi phạm bất kỳ điều kiện nào -> ném `InvalidDocumentException` (`HTTP 400 Bad Request`).

### BR-04: Pipeline xử lý AI 4 bước (Template Method) & 3 Loại tài liệu
Mọi job AI đều đi qua **đúng 4 bước cố định**:
1. **`validate()`** *(Progress: `0%` -> `10%`, Status: `QUEUED`)*: Kiểm tra quy tắc riêng của từng loại tài liệu.
2. **`extractText()`** *(Progress: `30%`, Status: `EXTRACTING`)*: Chuẩn hóa văn bản, trích xuất các trường thông tin chính (từ khóa kỹ năng, điều khoản, số tiền...).
3. **`analyze()`** *(Progress: `70%`, Status: `ANALYZING`)*: Gọi `AiScoringStrategy` để tính điểm (`0–100`) và mô phỏng thời gian xử lý nặng (`1500ms – 3000ms`).
4. **`buildReport()`** *(Progress: `100%`, Status: `COMPLETED`)*: Tổng hợp `score`, `summary`, `extracted_json`, `processing_time_ms` và lưu vào `job_reports`.

#### Nghiệp vụ chấm điểm theo từng loại tài liệu:
| `JobType` | Mục tiêu trích xuất (`extracted_json`) | Logic chấm điểm (0–100) | Thời gian mô phỏng |
| :--- | :--- | :--- | :--- |
| **`CV_SCORING`** | Kỹ năng (Java, Spring, React, SQL, Docker...), số năm kinh nghiệm, học vấn. | Cộng điểm theo số lượng từ khóa kỹ năng khớp + độ dài mô tả kinh nghiệm. | `~1500ms` |
| **`CONTRACT_AUDIT`** | Các bên ký kết, giá trị hợp đồng, thời hạn, điều khoản phạt/bảo mật. | Bắt đầu 100 điểm, trừ điểm nếu thiếu điều khoản bắt buộc hoặc phát hiện từ khóa rủi ro. | `~2500ms` |
| **`INVOICE_OCR`** | Mã hóa đơn, ngày lập, thuế VAT, tổng tiền, danh sách mặt hàng. | Chấm điểm theo độ đầy đủ các trường hóa đơn hợp lệ (mã, ngày, số tiền, thuế). | `~2000ms` |

#### Chiến lược chấm điểm (`AiScoringStrategy`):
- **`FastRuleStrategy`**: Chấm điểm nhanh theo luật từ khóa (dùng mặc định cho `FREE` hoặc unit test nhanh).
- **`HeavyLlmMockStrategy`**: Mô phỏng phân tích sâu hơn, tốn thời gian hơn và có xác suất mô phỏng timeout `AiInferenceTimeoutException` (5–10% khi bật cờ giả lập lỗi để test Retry & DLQ).

### BR-05: Vòng đời trạng thái Job (State Machine)

```mermaid
stateDiagram-v2
    [*] --> QUEUED: User nộp tài liệu hợp lệ
    QUEUED --> EXTRACTING: Worker bắt đầu trích xuất (30%)
    EXTRACTING --> ANALYZING: Hoàn tất trích xuất (70%)
    ANALYZING --> COMPLETED: Tạo JobReport thành công (100%)
    EXTRACTING --> FAILED: Lỗi không phục hồi / quá số lần retry
    ANALYZING --> FAILED: AiInferenceTimeoutException (quá 2 lần retry -> DLQ)
    FAILED --> QUEUED: Admin bấm Re-queue từ DLQ (reset retry_count)
```

Quy tắc chuyển trạng thái:
- Job ở trạng thái `COMPLETED` là trạng thái kết thúc, không được chạy lại.
- Job ở trạng thái `FAILED` phải lưu rõ `error_message` và tăng `retry_count`.
- Chỉ Admin mới có quyền đưa job `FAILED` từ DLQ quay lại `QUEUED`.

### BR-06: Xử lý Đồng bộ (Sync) vs Bất đồng bộ (Async - RabbitMQ)
Hệ thống hỗ trợ cờ cấu hình `app.mode.async-enabled` (`false` ở Giai đoạn 2–5, `true` ở Giai đoạn 6–7):
- **Chế độ Sync (`false`)**: `POST /api/jobs` lưu DB -> chạy luôn pipeline AI trong HTTP thread -> lưu `job_reports` -> trả `200 OK` kèm kết quả.
- **Chế độ Async (`true`)**:
  - `POST /api/jobs` chỉ validate + lưu DB (`status = QUEUED`, `progress = 0`) -> đẩy message vào RabbitMQ -> trả ngay **`202 Accepted`** kèm `jobId`.
  - User `PRO` đi vào queue `ai.jobs.pro` (routing key `job.pro`, concurrency cao: `3–6` consumer).
  - User `FREE` đi vào queue `ai.jobs.free` (routing key `job.free`, concurrency thấp: `1–2` consumer).
  - Khi Consumer gặp lỗi `AiInferenceTimeoutException`: retry tối đa **2 lần**. Nếu vẫn lỗi -> chuyển sang Dead Letter Queue (`ai.jobs.dlq`) và cập nhật DB `status = FAILED`.

### BR-07: Cập nhật tiến độ Real-time & ETA
- Mỗi khi job đổi tiến độ (`0% -> 30% -> 70% -> 100%` hoặc `FAILED`), hệ thống:
  1. Cập nhật cache nóng `InMemoryJobTracker` (`ConcurrentHashMap`).
  2. (Từ Giai đoạn 5) Đẩy event qua WebSocket STOMP tới `/user/queue/job-progress` (chỉ chủ sở hữu job nhận được) và cập nhật thống kê tổng tới `/topic/admin-stats`.
- **ETA (Thời gian chờ ước tính)**: Tính trung bình trượt (sliding window) `processing_time_ms` của **20 job hoàn thành gần nhất** bằng `ArrayDeque<Long>`.

---

## 3. Thiết kế Database-First (MySQL 8.0)

> **Nguyên tắc Database-First trong dự án này**:
> 1. Thiết kế và chạy script SQL tạo bảng trong MySQL **trước** (dùng `V1__init_schema.sql` với Flyway hoặc init script).
> 2. Trong `application.yaml`, chuyển `spring.jpa.hibernate.ddl-auto` từ `update` sang **`validate`** để Hibernate chỉ kiểm tra Entity Java có khớp 100% với bảng MySQL hay không — **không tự ý sửa schema**.

### 3.1. Sơ đồ quan hệ (ERD)

```mermaid
erDiagram
    users ||--o{ ai_jobs : "submits"
    ai_jobs ||--o| job_reports : "produces"

    users {
        BIGINT id PK
        VARCHAR email UK
        VARCHAR full_name
        VARCHAR provider
        VARCHAR role
        VARCHAR tier
        INT daily_quota_used
        DATE quota_reset_date
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    ai_jobs {
        CHAR_36 id PK
        BIGINT user_id FK
        VARCHAR file_name
        MEDIUMTEXT raw_content
        VARCHAR job_type
        VARCHAR status
        TINYINT progress
        INT retry_count
        BIGINT processing_time_ms
        TEXT error_message
        TIMESTAMP created_at
        TIMESTAMP completed_at
    }

    job_reports {
        BIGINT id PK
        CHAR_36 job_id FK, UK
        TINYINT score
        TEXT summary
        JSON extracted_json
        TIMESTAMP created_at
    }
```

### 3.2. Chi tiết các bảng & Ràng buộc

#### 1. Bảng `users`
| Cột | Kiểu MySQL | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | Khóa chính |
| `email` | `VARCHAR(255)` | `NOT NULL, UNIQUE` | Email từ Google/GitHub |
| `full_name` | `VARCHAR(150)` | `NOT NULL` | Tên hiển thị |
| `provider` | `VARCHAR(20)` | `NOT NULL` | `GOOGLE` hoặc `GITHUB` |
| `role` | `VARCHAR(20)` | `NOT NULL, DEFAULT 'USER'` | `USER` hoặc `ADMIN` |
| `tier` | `VARCHAR(20)` | `NOT NULL, DEFAULT 'FREE'` | `FREE` hoặc `PRO` |
| `daily_quota_used` | `INT` | `NOT NULL, DEFAULT 0` | Số job đã nộp trong ngày |
| `quota_reset_date` | `DATE` | `NOT NULL` | Ngày tính quota hiện tại |
| `created_at` | `TIMESTAMP` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP` | Thời điểm tạo |
| `updated_at` | `TIMESTAMP` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật |

#### 2. Bảng `ai_jobs`
| Cột | Kiểu MySQL | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `CHAR(36)` | `PK` | UUID của job (dễ dùng cho RabbitMQ & WebSocket) |
| `user_id` | `BIGINT` | `NOT NULL, FK -> users(id)` | Chủ sở hữu job |
| `file_name` | `VARCHAR(255)` | `NOT NULL` | Tên tài liệu |
| `raw_content` | `MEDIUMTEXT` | `NOT NULL` | Nội dung văn bản nộp vào |
| `job_type` | `VARCHAR(30)` | `NOT NULL` | `CV_SCORING`, `CONTRACT_AUDIT`, `INVOICE_OCR` |
| `status` | `VARCHAR(20)` | `NOT NULL, DEFAULT 'QUEUED'` | `QUEUED`, `EXTRACTING`, `ANALYZING`, `COMPLETED`, `FAILED` |
| `progress` | `TINYINT` | `NOT NULL, DEFAULT 0, CHECK (0..100)` | Tiến độ `%` |
| `retry_count` | `INT` | `NOT NULL, DEFAULT 0` | Số lần đã retry |
| `processing_time_ms` | `BIGINT` | `NULL` | Tổng thời gian xử lý (ms) |
| `error_message` | `TEXT` | `NULL` | Lý do lỗi nếu `FAILED` |
| `created_at` | `TIMESTAMP` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP` | Thời điểm tạo job |
| `completed_at` | `TIMESTAMP` | `NULL` | Thời điểm hoàn tất/thất bại |

**Indexes quan trọng trên `ai_jobs`**:
- `idx_ai_jobs_user_created (user_id, created_at DESC)`: Tăng tốc màn hình Dashboard lấy danh sách job của user.
- `idx_ai_jobs_status (status)`: Tăng tốc lọc job đang chạy hoặc job `FAILED` cho Admin.

#### 3. Bảng `job_reports`
| Cột | Kiểu MySQL | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | Khóa chính |
| `job_id` | `CHAR(36)` | `NOT NULL, UNIQUE, FK -> ai_jobs(id) ON DELETE CASCADE` | Quan hệ 1-1 với `ai_jobs` |
| `score` | `TINYINT` | `NOT NULL, CHECK (0..100)` | Điểm AI chấm (0–100) |
| `summary` | `TEXT` | `NOT NULL` | Tóm tắt kết quả phân tích |
| `extracted_json` | `JSON` | `NOT NULL` | Dữ liệu trích xuất dạng JSON |
| `created_at` | `TIMESTAMP` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP` | Thời điểm tạo báo cáo |

---

## 4. Hợp đồng API chính (REST Endpoints)

### 4.1. Auth API (`/api/auth`)
| Method | Endpoint | Quyền | Mô tả |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/auth/me` | Authenticated | Lấy thông tin user hiện tại (`email`, `role`, `tier`, `dailyQuotaUsed`). |
| `POST` | `/api/auth/logout` | Authenticated | Xóa cookie JWT + thêm token vào blacklist. Trả `204 No Content`. |

### 4.2. Job API (`/api/jobs`)
| Method | Endpoint | Quyền | Mô tả & HTTP Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/jobs` | `USER`, `ADMIN` | Nộp tài liệu mới. Sync -> `200 OK`; Async -> `202 Accepted`. Lỗi input -> `400`; Hết quota -> `429`. |
| `GET` | `/api/jobs` | `USER`, `ADMIN` | Lấy danh sách job của user hiện tại (hỗ trợ filter theo `status`, `jobType`, phân trang). |
| `GET` | `/api/jobs/{id}` | Owner / `ADMIN` | Xem chi tiết 1 job + `JobReport` (nếu đã `COMPLETED`). Sai chủ -> `403`; Không thấy -> `404`. |
| `DELETE` | `/api/jobs/{id}` | Owner / `ADMIN` | Xóa job (tự cascade xóa `job_reports`). Trả `204 No Content`. |
| `GET` | `/api/jobs/stats` | `USER`, `ADMIN` | Thống kê điểm trung bình, số lượng theo `JobType` và ETA hiện tại. |

### 4.3. Admin API (`/api/admin`)
| Method | Endpoint | Quyền | Mô tả |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/admin/jobs` | `ADMIN` | Xem toàn bộ job trong hệ thống (có filter `status`, `tier`). |
| `GET` | `/api/admin/dlq` | `ADMIN` | Xem danh sách các job `FAILED` đang nằm trong DLQ. |
| `POST` | `/api/admin/dlq/{jobId}/requeue` | `ADMIN` | Đẩy job lỗi quay lại hàng đợi xử lý (`QUEUED`). |

### 4.4. Chuẩn Response Lỗi (Global Exception Handling)
Mọi lỗi từ API đều trả JSON thống nhất:
```json
{
  "timestamp": "2026-12-14T21:30:00Z",
  "status": 400,
  "error": "INVALID_DOCUMENT",
  "message": "File name must not be blank",
  "path": "/api/jobs"
}
```
