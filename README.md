# DocuFlow AI – Document & AI Job Processing Hub

## Yêu cầu môi trường
- **Java**: JDK 21 (`java -version`)
- **Node.js**: v18+ (`node -v`)
- **Docker Desktop** (`docker -v`)

---

## Hướng dẫn chạy dự án (Local)

### 1. Khởi động MySQL (Docker)
Mở Docker Desktop, sau đó chạy tại thư mục gốc `docuflow_ai`:
```bash
docker compose up -d
docker ps
```
*(Đợi container `docuflow-mysql` ở trạng thái `Up`, cổng host `3307`).*

### 2. Chạy Backend (Spring Boot + Gradle)
```bash
cd backend
gradlew.bat test      # Chạy JUnit test
gradlew.bat bootRun   # Khởi động server tại http://localhost:8080
```

### 3. Chạy Frontend (ReactJS + Vite)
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
- **Kịch bản**: Giả lập **200 virtual users** mở Dashboard trong **10 giây** bằng [benchmark/PollingVsWsBenchmark.java](benchmark/PollingVsWsBenchmark.java) (Java 21 Virtual Threads + `HttpClient` / `WebSocket`).
- **Lệnh chạy lại benchmark**:
  ```bash
  java benchmark/PollingVsWsBenchmark.java 200 10
  ```

| Chỉ số đo (200 users / 10 giây) | HTTP Polling (1s) | WebSocket (STOMP) | Cải thiện |
| :--- | :---: | :---: | :--- |
| **HTTP Requests gửi tới Backend** | `1,844` (`184.4 req/s`) | **`0`** (`0.0 req/s`) | **Giảm 100%** tải HTTP & MySQL khi rảnh |
| **HTTP Avg Latency** | `569.5 ms` | `N/A` (0 HTTP req) | Tránh nghẽn HikariCP connection pool |
| **HTTP p95 Latency** | `1,090 ms` (> 1 giây) | `N/A` | Loại bỏ độ trễ nghẽn cổ chai |
| **Kết nối WebSocket hoạt động** | `0` | **`200 / 200`** (`0` lỗi) | Duy trì kết nối ổn định |
| **Tổng dữ liệu truyền tải (10s)** | `567.2 KB` (~3.4 MB/phút) | **`10.0 KB`** (frame handshake) | **Giảm 98.2% băng thông** |

### 2. Xử lý Đồng bộ (Sync) vs Bất đồng bộ (RabbitMQ Priority Queues)
*(Sẽ cập nhật số liệu thực tế sau khi hoàn thiện Giai đoạn 6 & 7).*
