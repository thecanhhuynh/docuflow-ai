# DocuFlow AI – Document & AI Job Processing Hub

## Yêu cầu môi trường
- **Java**: JDK 21 (`java -version`)
- **Node.js**: v18+ (`node -v`)
- **Docker Desktop** (`docker -v`)

---

## Hướng dẫn chạy dự án

### Cách 1: Chạy trọn bộ bằng Docker Compose (Khuyên dùng – 1 lệnh duy nhất)
Mở Docker Desktop, sau đó chạy tại thư mục gốc:
```bash
docker compose up --build -d
docker compose ps
```
Hệ thống sẽ tự động khởi động 4 service theo đúng thứ tự `healthcheck`:
- **Frontend (React + Nginx Reverse Proxy)**: `http://localhost:3000`
- **Backend API (Spring Boot 4.2 + Java 21, giới hạn `1 CPU / 512MB RAM`)**: `http://localhost:8080`
- **RabbitMQ Management UI**: `http://localhost:15672` (`docuflow` / `docuflowpassword`)
- **MySQL 8.0**: `localhost:3307` (`docuflow` / `docuflowpassword`, DB `docuflow_db`)

### Cách 2: Chạy Local (Dev Mode)

#### 1. Khởi động hạ tầng MySQL & RabbitMQ (Docker)
```bash
docker compose up -d mysql rabbitmq
docker compose ps
```
*(Đợi container `docuflow-mysql` & `docuflow-rabbitmq` ở trạng thái `healthy`).*

#### 2. Chạy Backend (Spring Boot + Gradle)
```bash
cd backend
gradlew.bat test      # Chạy JUnit test
gradlew.bat bootRun   # Khởi động server tại http://localhost:8080
```

#### 3. Chạy Frontend (ReactJS + Vite)
Mở một terminal khác:
```bash
cd frontend
npm install           # Chỉ cần chạy lần đầu
npm run dev           # Khởi động UI tại http://localhost:5173
```

### 4. Kết nối Database (MySQL Workbench / CLI)

#### MySQL Workbench
Tạo connection mới với các thông số sau:

| Thông số | Giá trị |
| :--- | :--- |
| **Connection Method** | `Standard (TCP/IP)` |
| **Hostname** | `127.0.0.1` (hoặc `localhost`) |
| **Port** | `3307` |
| **Username** | `docuflow` |
| **Password** | `docuflowpassword` |
| **Default Schema** | `docuflow_db` |

#### Kiểm tra nhanh bằng dòng lệnh (Docker CLI)
```bash
docker exec docuflow-mysql mysql -h 127.0.0.1 -udocuflow -pdocuflowpassword docuflow_db -e "SHOW TABLES; SELECT version, description, script, success FROM flyway_schema_history;"
```

### 5. Tắt các service Docker khi xong việc
```bash
docker compose down
```
*(Nếu muốn xóa luôn dữ liệu DB để tạo lại từ đầu: `docker compose down -v`).*

---

## Benchmark & Số liệu đo thực tế (Trước & Sau tối ưu)

### 1. HTTP Polling (1s) vs WebSocket (STOMP)
- **Kịch bản**: Giả lập **200 / 500 / 1,000 virtual users** mở Dashboard trong **10 giây** bằng [benchmark/PollingVsWsBenchmark.java](benchmark/PollingVsWsBenchmark.java) (Java 21 Virtual Threads + `HttpClient` / `WebSocket`).
- **Lệnh chạy lại benchmark**:
  ```bash
  java benchmark/PollingVsWsBenchmark.java 200 10
  java benchmark/PollingVsWsBenchmark.java 500 10
  java benchmark/PollingVsWsBenchmark.java 1000 10
  ```

#### Mốc 200 Virtual Users (10 giây)
| Chỉ số đo (200 users / 10 giây) | HTTP Polling (1s) | WebSocket (STOMP) | Cải thiện |
| :--- | :---: | :---: | :--- |
| **HTTP Requests gửi tới Backend** | `1,844` (`184.4 req/s`) | **`0`** (`0.0 req/s`) | **Giảm 100%** tải HTTP & MySQL khi rảnh |
| **HTTP Avg Latency** | `569.5 ms` | `N/A` (0 HTTP req) | Tránh nghẽn HikariCP connection pool |
| **HTTP p95 Latency** | `1,090 ms` (> 1 giây) | `N/A` | Loại bỏ độ trễ nghẽn cổ chai |
| **Kết nối WebSocket hoạt động** | `0` | **`200 / 200`** (`0` lỗi) | Duy trì kết nối ổn định |
| **Tổng dữ liệu truyền tải (10s)** | `567.2 KB` (~3.4 MB/phút) | **`10.0 KB`** (frame handshake) | **Giảm 98.2% băng thông** |

#### Mốc 500 Virtual Users (10 giây)
| Chỉ số đo (500 users / 10 giây) | HTTP Polling (1s) | WebSocket (STOMP) | Cải thiện |
| :--- | :---: | :---: | :--- |
| **HTTP Requests gửi tới Backend** | `4,729` (`472.9 req/s`) | **`0`** (`0.0 req/s`) | **Giảm 100%** tải HTTP & MySQL khi rảnh |
| **HTTP Avg Latency** | `238.6 ms` | `N/A` (0 HTTP req) | Không tranh chấp DB pool |
| **HTTP p95 Latency** | `1,427 ms` (> 1.4 giây) | `N/A` | Vượt chu kỳ polling 1s ở HTTP |
| **Kết nối WebSocket hoạt động** | `0` | **`500 / 500`** (`0` lỗi) | Handshake TB `174.0 ms` |
| **Tổng dữ liệu truyền tải (10s)** | `9,324.1 KB` (~54.6 MB/phút) | **`24.9 KB`** (frame handshake) | **Giảm 99.7% băng thông** |

#### Mốc 1,000 Virtual Users (10 giây)
| Chỉ số đo (1,000 users / 10 giây) | HTTP Polling (1s) | WebSocket (STOMP) | Cải thiện |
| :--- | :---: | :---: | :--- |
| **HTTP Requests gửi tới Backend** | `7,945` (`794.5 req/s`) | **`0`** (`0.0 req/s`) | **Giảm 100%** tải HTTP & MySQL khi rảnh |
| **HTTP Avg Latency** | `1,139.3 ms` (> 1.1 giây) | `N/A` (0 HTTP req) | Polling bị nghẽn nặng (không đạt nổi 10k req) |
| **HTTP p95 Latency** | `1,849 ms` (~1.85 giây) | `N/A` | Loại bỏ hoàn toàn nghẽn cổ chai |
| **Kết nối WebSocket hoạt động** | `0` | **`1,000 / 1,000`** (`0` lỗi) | Handshake TB `316.3 ms`, giữ ổn định 1k kết nối |
| **Tổng dữ liệu truyền tải (10s)** | `15,665.0 KB` (~91.8 MB/phút) | **`49.8 KB`** (frame handshake) | **Giảm 99.7% băng thông** |

### 2. Xử lý Đồng bộ (Sync) vs Bất đồng bộ (RabbitMQ Priority Queues)
- **Môi trường đo**: Container `docuflow-backend` giới hạn **`1.0 CPU / 512MB RAM`**, `TOMCAT_MAX_THREADS=20`, mỗi job AI mô phỏng `~1.5s`.
- **Kịch bản đo** bằng [benchmark/SyncVsAsyncBenchmark.java](benchmark/SyncVsAsyncBenchmark.java) (Java 21 Virtual Threads):
  - **Case Study 1 (Traffic Spike)**: Bắn đồng thời **150 request `POST /api/jobs`**.
  - **Case Study 2 (Priority Isolation)**: User `FREE` nộp dồn **100 job**, ngay sau 500ms user `PRO` nộp 1 job -> đo thời gian hoàn tất end-to-end của job `PRO`.
  - **Case Study 3 (Cascade Failure Isolation)**: Đo latency `GET /api/jobs` song song trong lúc hệ thống đang chịu tải spike.
- **Lệnh chạy lại benchmark**:
  ```bash
  # Chế độ Sync:  ASYNC_ENABLED=false TOMCAT_MAX_THREADS=20 docker compose up -d --no-deps --force-recreate backend
  java benchmark/SyncVsAsyncBenchmark.java SYNC <freeUserId> <proUserId> 150 100 http://localhost:8080 130
  java benchmark/SyncVsAsyncBenchmark.java SYNC-50K <freeUserId> <proUserId> 150 100 http://localhost:8080 50000

  # Chế độ Async: ASYNC_ENABLED=true TOMCAT_MAX_THREADS=20 docker compose up -d --no-deps --force-recreate backend
  java benchmark/SyncVsAsyncBenchmark.java ASYNC <freeUserId> <proUserId> 150 100 http://localhost:8080 130
  java benchmark/SyncVsAsyncBenchmark.java ASYNC-50K <freeUserId> <proUserId> 150 100 http://localhost:8080 50000
  ```

#### Kịch bản A: Payload nhẹ (~130 ký tự / tài liệu)
| Chỉ số đo (`1 CPU / 512MB RAM`, `20` Tomcat threads) | Trước (`Sync - Không RabbitMQ`) | Sau (`Async - RabbitMQ Priority Queues`) | Mức cải thiện |
| :--- | :---: | :---: | :--- |
| **POST /api/jobs Thành công / Tổng (150 req)** | `106 / 150` | **`150 / 150`** | **Tiếp nhận 100%, không rớt job** |
| **Tỷ lệ lỗi / Timeout (%)** | `29.3%` (`44` lỗi) | **`0.0%`** (`0` lỗi) | **Giảm 100% lỗi** |
| **POST /api/jobs Avg Latency** | `12,222.4 ms` | **`1,449.5 ms`** | **Nhanh hơn 8.4x** (giảm `88.1%`) |
| **POST /api/jobs P95 Latency** | `22,779 ms` | **`2,718 ms`** | **Nhanh hơn 8.4x** (giảm `88.1%`) |
| **POST /api/jobs P99 Latency** | `22,981 ms` | **`2,812 ms`** | **Nhanh hơn 8.2x** (giảm `87.8%`) |
| **Thông lượng tiếp nhận (Throughput)** | `4.59 req/s` (`23.11s`) | **`47.80 req/s`** (`3.14s`) | **Tăng 10.4x thông lượng** |
| **`GET /api/jobs` trong lúc chịu tải (Case Study 3)** | `7,531.0 ms` (`1` lỗi) | **`2,779.0 ms`** (`0` lỗi) | **Nhanh hơn 2.7x, 0% lỗi** |
| **1 job `PRO` hoàn tất giữa 100 job `FREE` (Case Study 2)** | `18,015 ms` | **`4,811 ms`** *(xử lý AI `1,654 ms` trên làn `ai.jobs.pro`)* | **Nhanh hơn 3.7x** (cô lập làn VIP) |

#### Kịch bản B: Payload tối đa BR-01 (50,000 ký tự ≈ 50 KB / tài liệu)
| Chỉ số đo (`1 CPU / 512MB RAM`, `50,000` ký tự/job) | Trước (`Sync - Không RabbitMQ`) | Sau (`Async - RabbitMQ + Claim Check`) | Mức cải thiện |
| :--- | :---: | :---: | :--- |
| **POST /api/jobs Thành công / Tổng (150 req)** | `105 / 150` | **`150 / 150`** | **Tiếp nhận 100%, không rớt job** |
| **Tỷ lệ lỗi / Timeout (%)** | `30.0%` (`45` lỗi) | **`0.0%`** (`0` lỗi) | **Giảm 100% lỗi** |
| **POST /api/jobs Avg Latency** | `12,317.4 ms` | **`1,766.7 ms`** | **Nhanh hơn 7.0x** (giảm `85.7%`) |
| **POST /api/jobs P95 Latency** | `23,041 ms` | **`3,226 ms`** | **Nhanh hơn 7.1x** (giảm `86.0%`) |
| **POST /api/jobs P99 Latency** | `23,142 ms` | **`3,358 ms`** | **Nhanh hơn 6.9x** (giảm `85.5%`) |
| **Thông lượng tiếp nhận (Throughput)** | `4.51 req/s` (`23.26s`) | **`42.36 req/s`** (`3.54s`) | **Tăng 9.4x thông lượng** |
| **`GET /api/jobs` trong lúc chịu tải (Case Study 3)** | `7,680.0 ms` (`1` lỗi) | **`3,167.0 ms`** (`0` lỗi) | **Nhanh hơn 2.4x, 0% lỗi** |
| **1 job `PRO` hoàn tất giữa 100 job `FREE` (Case Study 2)** | `18,604 ms` | **`5,407 ms`** *(xử lý AI `1,634 ms` trên làn `ai.jobs.pro`)* | **Nhanh hơn 3.4x** (cô lập làn VIP) |
| **Dung lượng queue RabbitMQ (245 job = 12.25 MB raw)** | `N/A` | **`33.5 KB`** (`137 bytes/msg`) | **Giảm 99.7% RAM broker (Claim Check)** |

---

### 3. Ngưỡng chịu tải tối đa (Capacity Summary – 1 container Backend `1 CPU / 512MB RAM`)

| Chế độ / Bài đo | Mức tối đa đáp ứng ổn định (`0%` lỗi) | Tốc độ tối đa đo được / lý thuyết | Điểm nghẽn (Bottleneck) khi vượt ngưỡng |
| :--- | :---: | :---: | :--- |
| **Benchmark #1 – HTTP Polling (1s)** | `~200 – 500` concurrent users | `~473 req/s` ổn định; tới `1,000` users (`~795 req/s`) bị nghẽn (P95 `1.85s`) | Tomcat threads + MySQL HikariCP pool (`10` connections) |
| **Benchmark #1 – WebSocket (STOMP)** | **`1,000 – 2,000` concurrent users** | Đã kiểm chứng **`1,000 / 1,000`** kết nối (`0%` lỗi, `0` HTTP polling req) | RAM container (`512MB`) + Simple In-Memory Broker |
| **Benchmark #2 – Sync (`POST /api/jobs`)** | **`~4 – 5 req/s`** (~`10` request đồng thời) | Đạt **`4.5 – 4.6 req/s`**; bắn `150` req đồng thời rớt **`29.3% – 30.0%`** | Giữ `@Transactional` suốt `1.5s` làm cạn `10` DB connections & `20` Tomcat threads |
| **Benchmark #2 – Async RabbitMQ (Tiếp nhận / Burst)** | **`~42 – 48 req/s`** (~`2,500 – 2,900` job/phút) | Đã kiểm chứng **`150 / 150` req đồng thời (`0%` lỗi)** ở cả `130B` (`47.8 req/s`) & `50KB` (`42.4 req/s`) | `1.0 CPU` + HikariCP `10` connections (`INSERT` DB + verify JWT) |
| **Benchmark #2 – Async RabbitMQ (Xử lý AI thực tế)** | **`~5.3 jobs/giây`** (`~320 jobs/phút`) | Làn `PRO` (`3–6` workers): **`~2 – 4 jobs/s`**<br>Làn `FREE` (`1–2` workers): **`~0.7 – 1.3 jobs/s`** | Tổng số consumer (`max 8` luồng) × thời gian AI (`~1.5s/job`) |
