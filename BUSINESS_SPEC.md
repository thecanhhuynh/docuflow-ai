# DocuFlow AI – Tài liệu Đặc tả Nghiệp vụ (Business Specification v2.0)

> Tài liệu này định nghĩa **định vị sản phẩm, quy tắc nghiệp vụ (Business Rules), vòng đời dữ liệu, thiết kế Database-First (MySQL) và hợp đồng API** cho hệ thống **DocuFlow AI** theo định hướng **Real AI First (Gemini)**. Mọi triển khai Backend (Java/Spring Boot) và Frontend (ReactJS) phải tuân thủ tài liệu này.

---

## 1. Định vị sản phẩm, Người dùng mục tiêu & Vai trò (Actors)

### 1.1. Định vị & Persona
- **Định vị (Real AI First)**: **DocuFlow AI** là trợ lý phân tích tài liệu thực tế sử dụng **Google Gemini AI** làm động cơ phân tích mặc định (chế độ mô phỏng chỉ dùng cho kiểm thử tự động và benchmark hiệu năng nội bộ).
- **Người dùng mục tiêu**: **Cá nhân & Văn phòng đa năng (B2C / Freelancer)** — phục vụ nhu cầu rà soát CV, kiểm tra hợp đồng và đánh giá/tóm tắt tài liệu tự do.
- **Phạm vi làm việc**: Không gian làm việc **cá nhân độc lập**, hỗ trợ **tạo liên kết chia sẻ chỉ đọc (read-only)** cho báo cáo phân tích.

### 1.2. Vai trò (Roles) & Gói dịch vụ (Tiers)

| Vai trò | Gói (Tier) | Quyền hạn chính |
| :--- | :--- | :--- |
| **Guest** (Chưa đăng nhập) | — | Truy cập trang Đăng nhập / Đăng ký, xem báo cáo công khai qua **link chia sẻ chỉ đọc** (`/share/{token}`), và `/actuator/health`. |
| **User** (`ROLE_USER`) | `FREE` | Tối đa **5 lượt/ngày**, tối đa **2 job xử lý song song**, tài liệu `<= 15,000` ký tự / `<= 2 MB`, làn xử lý thường (`ai.jobs.free`). Quản lý & chia sẻ tài liệu của chính mình. |
| **User** (`ROLE_USER`) | `PRO` | Tối đa **100 lượt/ngày**, tối đa **10 job xử lý song song**, tài liệu `<= 50,000` ký tự / `<= 10 MB`, làn xử lý ưu tiên (`ai.jobs.pro`). Quản lý & chia sẻ tài liệu của chính mình. |
| **Admin** (`ROLE_ADMIN`) | `PRO` | Toàn quyền giám sát hệ thống (thống kê tổng, biểu đồ xu hướng 7–30 ngày), xem danh sách job toàn hệ thống *(không xem nội dung gốc `raw_content`)*, xử lý DLQ (đơn lẻ & hàng loạt), quản lý người dùng (`ACTIVE`/`LOCKED`, đổi gói `FREE <-> PRO`, reset quota ngày). |

---

## 2. Quy tắc nghiệp vụ cốt lõi (Business Rules)

### BR-01: Tài khoản, Xác thực, Phân quyền & Phiên đăng nhập
1. **Phương thức đăng nhập**:
   - **OAuth2**: Google và GitHub.
   - **Email & Mật khẩu**: Đăng ký tài khoản mới (mật khẩu tối thiểu 8 ký tự, mã hóa `BCrypt`) và đăng nhập truyền thống. **Không sử dụng gửi Email** (không có luồng gửi mail xác thực/thông báo).
   - **Liên kết theo Email**: Nếu người dùng đăng nhập OAuth2 bằng email đã tồn tại trong hệ thống, hệ thống liên kết vào cùng 1 tài khoản `users` (giữ nguyên `role`, `tier`, `status`).
2. **Trạng thái tài khoản**: `ACTIVE` (mặc định khi tạo mới) hoặc `LOCKED` (do Admin khóa). Tài khoản `LOCKED` bị từ chối đăng nhập và bị chặn ngay lập tức ở mọi request API (`403 Forbidden`).
3. **Chống đoán mật khẩu (Brute-force Protection)**: Nhập sai mật khẩu **5 lần liên tiếp** sẽ tạm khóa đăng nhập tài khoản trong **15 phút** (`423 Locked` / `429 Too Many Requests`).
4. **Phiên đăng nhập & Đăng xuất bền vững**:
   - Sau khi xác thực thành công, Backend cấp **JWT (thời hạn 24 giờ)** lưu trong `HttpOnly Cookie`.
   - Khi lọc xác thực (`JwtAuthenticationFilter`), hệ thống kiểm tra token không nằm trong bảng `token_blacklist` (lưu bền vững trong MySQL, không mất khi restart) và kiểm tra trạng thái `status == ACTIVE` của người dùng để việc **Đăng xuất** hoặc **Khóa tài khoản** có hiệu lực ngay lập tức.
5. **Quyền sở hữu (Ownership)**: User thường chỉ được thao tác trên `ai_jobs` có `user_id` trùng với mình; truy cập tài liệu người khác trả về `403 Forbidden`. Ngoại lệ duy nhất là **link chia sẻ chỉ đọc** hợp lệ (trả về dữ liệu đã lọc, ẩn `raw_content` và email chủ sở hữu).

### BR-02: Gói dịch vụ (Tier), Quota & Chính sách hoàn lượt
1. **Hạn mức theo ngày (múi giờ `Asia/Ho_Chi_Minh` – `GMT+7`)**:
   - `FREE`: **5 lượt/ngày** (cấu hình được).
   - `PRO`: **100 lượt/ngày** (cấu hình được).
   - Reset về `0` vào **00:00 `GMT+7`**. Cả `GET /api/auth/me` lẫn `POST /api/jobs` đều phải áp dụng logic kiểm tra ngày `GMT+7` để giao diện hiển thị ngay `0/limit` khi sang ngày mới.
2. **Giới hạn xử lý đồng thời (Concurrent Active Jobs)**:
   - Tại một thời điểm, số job ở trạng thái `QUEUED` / `EXTRACTING` / `ANALYZING` của 1 user không vượt quá **`2` (`FREE`)** hoặc **`10` (`PRO`)**. Vượt ngưỡng trả `429 Too Many Requests`.
3. **Trừ lượt & Hoàn lượt tự động**:
   - Trừ `1` lượt (`daily_quota_used + 1`) trong cùng transaction khi tạo job hợp lệ.
   - **Tự động hoàn `1` lượt** (`daily_quota_used = max(0, daily_quota_used - 1)` nếu job tạo trong cùng ngày `GMT+7`) khi:
     - Job chuyển sang `FAILED` (do lỗi hệ thống/AI).
     - Người dùng **Hủy (`CANCELLED`)** job kịp lúc đang ở trạng thái `QUEUED`.
4. **Nâng cấp / Hạ cấp gói**:
   - Gói `PRO` hỗ trợ trường `tier_expires_at` (tùy chọn; `NULL` = không giới hạn thời hạn). Khi quá hạn, hệ thống tự hạ về `FREE`.
   - Giai đoạn vận hành trước mắt: Admin nâng/hạ gói thủ công qua trang Quản lý Người dùng; khi hết lượt, giao diện hiển thị thời điểm reset và nút điều hướng tới thông tin nâng cấp gói.
   - Giai đoạn cuối: Tích hợp cổng thanh toán thật (VNPay / MoMo / Stripe) với bảng lịch sử giao dịch `payment_transactions` để tự động kích hoạt/gia hạn gói `PRO`.

### BR-03: Loại tài liệu, Nhập liệu & Kiểm tra đầu vào
1. **3 loại phân tích cố định (`JobType`)**:
   - `CV_SCORING`: Chấm điểm & góp ý CV.
   - `CONTRACT_AUDIT`: Rà soát rủi ro & điều khoản hợp đồng.
   - `GENERAL_REVIEW`: Tóm tắt & đánh giá tài liệu tự do.
   *(Loại bỏ `INVOICE_OCR` so với v1).*
2. **Cách nhập liệu**:
   - **Upload tệp**: Hỗ trợ `.pdf`, `.docx`, `.txt`, `.md`, `.json`. Hệ thống tự động bóc tách văn bản từ nội dung tệp.
   - **Dán văn bản trực tiếp**: Người dùng nhập tiêu đề tài liệu tự do (**không bắt buộc** có đuôi mở rộng) và dán nội dung văn bản.
3. **Kiểm tra đầu vào (Validation)**:
   - `fileName`: Không rỗng/blank, tối đa `255` ký tự. Nếu là upload tệp, đuôi mở rộng phải thuộc `.pdf`, `.docx`, `.txt`, `.md`, `.json`.
   - `rawContent`: Không rỗng/blank, tối thiểu `20` ký tự; tối đa **`15,000` ký tự (`FREE`)** hoặc **`50,000` ký tự (`PRO`)**.
   - Dung lượng tệp tải lên: Tối đa **`2 MB` (`FREE`)** hoặc **`10 MB` (`PRO`)**.
   - `referenceContext` (Ngữ cảnh đi kèm): **Tùy chọn** cho cả 3 loại tài liệu, tối đa **`20,000` ký tự** (CV: JD mục tiêu; Hợp đồng: Vai trò & tiêu điểm rà soát; Tài liệu tự do: Mục tiêu đánh giá / câu hỏi trọng tâm).
   - Vi phạm đầu vào trả `400 Bad Request` (`INVALID_DOCUMENT`); file quá dung lượng trả `413 Payload Too Large`.

### BR-04: Pipeline xử lý AI 4 bước (Real AI First – Gemini)
Mọi job đi qua 4 bước chuẩn hóa (`Template Method`):
1. **`validate()`** *(Progress `0% -> 10%`, Status `QUEUED`)*: Kiểm tra quy tắc đầu vào và gói người dùng.
2. **`extractText()`** *(Progress `30%`, Status `EXTRACTING`)*: Giải mã nội dung, chuẩn hóa văn bản đầu vào và ngữ cảnh (`reference_context`).
3. **`analyze()`** *(Progress `70%`, Status `ANALYZING`)*: Gọi `AiScoringStrategy` (mặc định `GeminiScoringStrategy`, sử dụng JSON Structured Output theo từng `JobType`).
4. **`buildReport()`** *(Progress `100%`, Status `COMPLETED`)*: Lưu `score (0–100)`, `summary`, `extracted_json` (cấu trúc chuẩn hóa theo loại tài liệu) và `processing_time_ms` vào `job_reports`.

### BR-05: Vòng đời trạng thái Job (State Machine), Phân loại lỗi & Retry/Cancel
```mermaid
stateDiagram-v2
    [*] --> QUEUED: User nộp tài liệu hợp lệ (-1 quota)
    QUEUED --> CANCELLED: User bấm Hủy kịp (+1 quota)
    QUEUED --> EXTRACTING: Worker bắt đầu xử lý (30%)
    EXTRACTING --> ANALYZING: Hoàn tất chuẩn hóa (70%)
    ANALYZING --> COMPLETED: Lưu JobReport thành công (100%)
    EXTRACTING --> FAILED: Lỗi PERMANENT hoặc quá retry (+1 quota)
    ANALYZING --> FAILED: Lỗi PERMANENT hoặc quá 2 lần retry TRANSIENT (+1 quota)
    FAILED --> QUEUED: User thử lại (TRANSIENT, tối đa 2 lần, -1 quota) hoặc Admin Re-queue DLQ
```

Quy tắc chi tiết:
1. **Phân loại lỗi (`error_type`)**:
   - `TRANSIENT` (Lỗi tạm thời): Timeout, Gemini `429` / `5xx`, lỗi mạng -> Tự động retry tối đa **2 lần** với giãn cách dài (`3s -> 6s`). Hết retry -> `FAILED` + vào DLQ + hoàn 1 quota.
   - `PERMANENT` (Lỗi không thể phục hồi): Nội dung bị bộ lọc an toàn từ chối, tệp hỏng/rỗng không bóc tách được -> Đánh `FAILED` **ngay lập tức** kèm thông báo dễ hiểu + hoàn 1 quota (không retry lãng phí).
2. **Thử lại thủ công (`FAILED -> QUEUED`)**:
   - **User**: Được bấm *"Thử lại"* trên tài liệu `FAILED` có `error_type = TRANSIENT`, tối đa **2 lần thử lại thủ công/tài liệu** (`manual_retry_count < 2`); kiểm tra & trừ lại `1` lượt quota.
   - **Admin**: Được Re-queue từng job hoặc **Batch Re-queue** (chỉ áp dụng cho các job `TRANSIENT`) từ trang DLQ.
3. **Hủy (`CANCELLED`) & Xóa (`DELETE`)**:
   - Chỉ được **Hủy** khi job đang `QUEUED` (hoàn 1 quota nếu chuyển trạng thái `QUEUED -> CANCELLED` thành công trước khi Worker nhận).
   - **Khóa Hủy & Xóa** khi job đang `EXTRACTING` hoặc `ANALYZING` (trả `409 Conflict`).
   - Chỉ được **Xóa** khi job ở trạng thái kết thúc (`COMPLETED`, `FAILED`, `CANCELLED`).

### BR-06: Xử lý Bất đồng bộ (RabbitMQ), Transactional Outbox & Idempotency
- Chế độ mặc định là **Async (`POST /api/jobs` -> `202 Accepted`)**.
- **Transactional Outbox**: Việc tạo/re-queue job (`INSERT/UPDATE ai_jobs`) và tạo sự kiện (`INSERT outbox_events`) chạy trong **cùng 1 ACID transaction MySQL**. `OutboxRelayScheduler` định kỳ quét và đẩy lên RabbitMQ (`job.pro` -> `ai.jobs.pro` 3–6 worker; `job.free` -> `ai.jobs.free` 1–2 worker).
- **Idempotency**: Worker kiểm tra trạng thái job trước khi xử lý; nếu job đã `COMPLETED` hoặc `CANCELLED` hoặc không tồn tại thì bỏ qua an toàn.

### BR-07: Báo cáo trực quan, Chia sẻ chỉ đọc & Lịch sử
1. **Hiển thị báo cáo**: Trình bày trực quan theo từng `JobType` (Điểm `0–100`, Tóm tắt, Điểm mạnh, Điểm cần cải thiện/Cảnh báo, Đề xuất hành động + khối đặc thù theo loại). **Không hiển thị JSON thô** trên giao diện người dùng.
2. **Sao chép & Lưu trữ**: Hỗ trợ nút **"Sao chép báo cáo dạng văn bản"** (formatted text). Lịch sử được lưu **vĩnh viễn** cho đến khi người dùng tự xóa.
3. **Liên kết chia sẻ chỉ đọc**:
   - Mặc định mọi tài liệu là **Riêng tư** (`share_token = NULL`).
   - Chủ sở hữu có thể tạo/thu hồi `share_token` (chuỗi ngẫu nhiên an toàn) bất kỳ lúc nào trên job `COMPLETED`.
   - Endpoint công khai `GET /api/public/shares/{token}` **chỉ trả về** `fileName`, `jobType`, `completedAt`, và `report` — **tuyệt đối không trả `rawContent`, `referenceContext` hay thông tin cá nhân/email chủ sở hữu**.

### BR-08: Bảo mật dữ liệu, Riêng tư, Phân trang & Thông báo
1. **Mã hóa tại nghỉ (Encryption-at-Rest)**: Cột `raw_content` và `reference_context` trong `ai_jobs` bắt buộc được **mã hóa ở tầng ứng dụng (AES-256-GCM)** trước khi lưu vào MySQL và giải mã khi Worker cần xử lý.
2. **Giới hạn quyền xem của Admin**: Admin chỉ xem được metadata (tên file, chủ sở hữu, gói, trạng thái, điểm, tóm tắt báo cáo, mã lỗi kỹ thuật), **không xem được `raw_content`**.
3. **AI Disclaimer**: Giao diện gửi tài liệu và màn hình báo cáo hiển thị lưu ý ngắn về việc nội dung được xử lý bởi AI (Gemini) và kết quả chỉ mang tính tham khảo (không thay thế tư vấn pháp lý đối với Hợp đồng).
4. **Phân trang cố định tại Backend**: Mọi API danh sách cố định `pageSize` từ cấu hình server:
   - User Jobs: `12/trang` | Admin Jobs: `15/trang` | Admin DLQ: `15/trang` | Admin Users: `20/trang`.
   - Client chỉ truyền `page >= 0`; nếu `page < 0` trả `400 Bad Request`.
5. **Thông báo trong ứng dụng**: Chỉ dùng **WebSocket STOMP real-time + Toast** (tự đồng bộ lại danh sách khi khôi phục kết nối); **không sử dụng Email**.

---

## 3. Thiết kế Database-First (MySQL 8.0)

> Giữ nguyên nguyên tắc Database-First: mọi thay đổi schema đi qua **Flyway Migration** (`V3__...`, `V4__...`) và Hibernate chạy chế độ `ddl-auto: validate`.

### 3.1. Sơ đồ quan hệ (ERD cập nhật)
```mermaid
erDiagram
    users ||--o{ ai_jobs : "submits"
    ai_jobs ||--o| job_reports : "produces"
    users ||--o{ payment_transactions : "pays (Phase Final)"

    users {
        BIGINT id PK
        VARCHAR email UK
        VARCHAR password_hash "NULL if OAuth-only"
        VARCHAR full_name
        VARCHAR provider "GOOGLE|GITHUB|LOCAL"
        VARCHAR role "USER|ADMIN"
        VARCHAR status "ACTIVE|LOCKED"
        VARCHAR tier "FREE|PRO"
        TIMESTAMP tier_expires_at "NULL"
        INT daily_quota_used
        DATE quota_reset_date
        INT failed_login_attempts
        TIMESTAMP locked_until "NULL"
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    ai_jobs {
        CHAR_36 id PK
        BIGINT user_id FK
        VARCHAR file_name
        MEDIUMTEXT raw_content "Encrypted AES-GCM"
        TEXT reference_context "Encrypted AES-GCM, NULL"
        VARCHAR job_type "CV_SCORING|CONTRACT_AUDIT|GENERAL_REVIEW"
        VARCHAR status "QUEUED|EXTRACTING|ANALYZING|COMPLETED|FAILED|CANCELLED"
        TINYINT progress
        INT retry_count
        INT manual_retry_count
        VARCHAR error_type "TRANSIENT|PERMANENT|NULL"
        TEXT error_message
        VARCHAR share_token UK "NULL"
        TIMESTAMP shared_at "NULL"
        BIGINT processing_time_ms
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

    token_blacklist {
        VARCHAR jti PK
        TIMESTAMP expires_at
    }

    outbox_events {
        BIGINT id PK
        CHAR_36 aggregate_id
        VARCHAR routing_key
        JSON payload
        BOOLEAN published
        TIMESTAMP created_at
        TIMESTAMP published_at
    }
```

---

## 4. Hợp đồng API chính (REST Endpoints cập nhật)

### 4.1. Auth & Public Share API
| Method | Endpoint | Quyền | Mô tả |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Đăng ký bằng Email, Mật khẩu, Họ tên. |
| `POST` | `/api/auth/login` | Public | Đăng nhập Email/Mật khẩu (kiểm tra `LOCKED` & giới hạn 5 lần sai / 15 phút), cấp JWT `HttpOnly Cookie`. |
| `GET` | `/api/auth/me` | Authenticated | Thông tin user hiện tại (kèm quota đã chuẩn hóa theo ngày `GMT+7`, `status`, `tierExpiresAt`, giới hạn đầu vào theo gói). |
| `POST` | `/api/auth/logout` | Authenticated | Xóa cookie JWT + lưu `jti` vào `token_blacklist` (MySQL). Trả `204`. |
| `GET` | `/api/public/shares/{token}` | **Public (Guest)** | Xem báo cáo chia sẻ chỉ đọc (ẩn `rawContent`, `referenceContext`, email chủ sở hữu). |

### 4.2. Job API (`/api/jobs`)
| Method | Endpoint | Quyền | Mô tả & HTTP Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/jobs` | `USER`, `ADMIN` | Nộp tài liệu dạng văn bản/JSON (`202 Accepted` khi Async). |
| `POST` | `/api/jobs/upload` | `USER`, `ADMIN` | Upload tệp thật (`multipart/form-data`: `.pdf`, `.docx`, `.txt`, `.md`, `.json`) + `jobType` + `referenceContext` -> tự bóc tách văn bản & tạo job (`202 Accepted`). |
| `GET` | `/api/jobs` | `USER`, `ADMIN` | Danh sách job của user, cố định `12/trang`, hỗ trợ lọc kết hợp Backend: `status` (gồm `IN_PROGRESS`), `jobType`, `keyword`, `page`. |
| `GET` | `/api/jobs/{id}` | Owner / `ADMIN` | Chi tiết job + báo cáo (Admin không nhận `rawContent`). |
| `POST` | `/api/jobs/{id}/cancel` | Owner | Hủy job đang `QUEUED` -> `CANCELLED` + hoàn 1 quota (`409` nếu đã chạy). |
| `POST` | `/api/jobs/{id}/retry` | Owner | Thử lại job `FAILED` loại `TRANSIENT` (tối đa 2 lần thủ công, trừ lại 1 quota). |
| `POST` | `/api/jobs/{id}/share` | Owner | Tạo hoặc lấy link chia sẻ chỉ đọc (chỉ áp dụng cho `COMPLETED`). |
| `DELETE` | `/api/jobs/{id}/share` | Owner | Thu hồi link chia sẻ công khai (`204`). |
| `DELETE` | `/api/jobs/{id}` | Owner / `ADMIN` | Xóa job (chỉ cho phép ở trạng thái `COMPLETED`, `FAILED`, `CANCELLED`; `409` nếu đang chạy). |
| `GET` | `/api/jobs/stats` | `USER`, `ADMIN` | Thống kê cá nhân (điểm TB, số lượng theo `JobType`, ETA). |

### 4.3. Admin API (`/api/admin`)
| Method | Endpoint | Quyền | Mô tả |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/admin/stats/overview` | `ADMIN` | Thống kê tổng toàn hệ thống (`activeJobs`, tổng job hôm nay/toàn thời gian, tỷ lệ lỗi, tổng user `FREE`/`PRO`). |
| `GET` | `/api/admin/stats/trends?days=7` | `ADMIN` | Dữ liệu biểu đồ xu hướng theo ngày (`days` trong khoảng `7..30`). |
| `GET` | `/api/admin/jobs` | `ADMIN` | Danh sách toàn bộ job (cố định `15/trang`), lọc Backend: `status`, `tier`, `jobType`, `keyword`, `page`. Kèm `ownerEmail`, `ownerTier`. |
| `GET` | `/api/admin/dlq` | `ADMIN` | Danh sách job `FAILED` có phân trang (cố định `15/trang`), kèm `errorType`, `retryCount`, `ownerEmail`. |
| `POST` | `/api/admin/dlq/{jobId}/requeue` | `ADMIN` | Đẩy 1 job lỗi quay lại hàng đợi (`202 Accepted`). |
| `POST` | `/api/admin/dlq/requeue-all` | `ADMIN` | Batch Re-queue toàn bộ job `FAILED` thuộc nhóm `TRANSIENT` trong 1 lời gọi API. |
| `GET` | `/api/admin/users` | `ADMIN` | Danh sách người dùng (cố định `20/trang`), lọc theo `tier`, `status`, `keyword` (email/tên). |
| `PATCH` | `/api/admin/users/{id}/status` | `ADMIN` | Khóa / Mở khóa tài khoản (`ACTIVE` / `LOCKED`; chặn tự khóa chính mình). |
| `PATCH` | `/api/admin/users/{id}/tier` | `ADMIN` | Nâng / Hạ gói `FREE <-> PRO` (kèm tùy chọn `tierExpiresAt`). |
| `POST` | `/api/admin/users/{id}/reset-quota` | `ADMIN` | Reset `daily_quota_used = 0` cho người dùng. |

### 4.4. Chuẩn Response Lỗi
Giữ nguyên cấu trúc JSON thống nhất từ Global Exception Handling (`timestamp`, `status`, `error`, `message`, `path`), bổ sung các mã lỗi nghiệp vụ mới: `ACCOUNT_LOCKED (403)`, `TOO_MANY_CONCURRENT_JOBS (429)`, `FILE_TOO_LARGE (413)`, `JOB_STATE_CONFLICT (409)`, `MANUAL_RETRY_LIMIT_EXCEEDED (400)`, `SHARE_LINK_NOT_FOUND (404)`.
