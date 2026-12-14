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
