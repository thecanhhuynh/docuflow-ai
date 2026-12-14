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

### 4. Tắt các service Docker khi xong việc
```bash
docker compose down
```
*(Nếu muốn xóa luôn dữ liệu DB để tạo lại từ đầu: `docker compose down -v`).*
