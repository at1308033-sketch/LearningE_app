# Hiện trạng Hệ thống LearningE (Current State Audit)

> **Mã tài liệu:** AUDIT-01  
> **Người thực hiện:** Phan Anh Tuấn (AI-TEAM)  
> **Ngày lập:** 01/12/2026  
> **Dự án:** Ứng dụng hỗ trợ học tiếng Anh LearningE (DAMH - HCMUTE)  

---

## 1. Tổng quan Kiến trúc

LearningE được thiết kế theo mô hình **Offline-First**, kết hợp giữa ứng dụng di động Android thuần Java và cụm backend Microservices giao tiếp qua gRPC:

```
[ Android App (Java 17, Room SQLite) ]
             │
             ▼ (gRPC via OkHttp / TLS)
[ Edge Gateway :50051 ] (Reverse Proxy, Rate Limit, Auth Interceptor)
   ├── Auth Service (:50052)         [SQLite + PBKDF2]
   ├── Sync Service (:50053)         [SQLite + Outbox Engine]
   ├── Content Service (:50054)      [MongoDB + Versioned Content]
   ├── Gamification Service (:50055) [MongoDB + Weekly XP Leaderboard]
   └── Insight Service (:50056)      [MongoDB + Audit Log & Analytics]
```

---

## 2. Phân tích Chi tiết Từng Thành phần

### 2.1. Phía Android App (`LearningE_app`)
- **Ngôn ngữ & Nền tảng:** Java 17, Android SDK compileSdk 37, minSdk 29.
- **Kiến trúc mã nguồn:** MVVM (Model - View - ViewModel) kết hợp `ServiceLocator` và `AppExecutors` tách luồng (main, dbRead, dbWrite, io).
- **Giao diện & Điều hướng:**
  - Material Design 3, ViewBinding, Navigation Component SafeArgs đa đồ thị (`nav_main.xml`, `nav_auth.xml`).
  - 5 tab điều hướng chính: Trang chủ (Home), Học từ (Learn), Luyện tập (Practice), Đề thi (Exam), Tôi (Me).
- **Lưu trữ CSDL thiết bị:**
  - SQLite cục bộ qua `DatabaseHelper`, nạp sẵn dữ liệu hạt giống 12 chủ đề từ vựng A1 chuẩn CEFR và 2 đề thi mẫu.
  - Hỗ trợ lưu trữ ngoại tuyến hoàn toàn khi mất mạng hoặc không đăng nhập.
- **Tính năng âm thanh & hệ thống:**
  - `TtsHelper`: Tích hợp Text-to-Speech phát âm chuẩn tiếng Anh giọng bản ngữ.
  - `ReminderScheduler`: Quản lý báo thức học tập hàng ngày (20:00) qua `AlarmManager` và `NotificationChannel`, tự khôi phục sau khi khởi động máy (`BootReceiver`).
- **Trải nghiệm người dùng mới (Guest Mode):**
  - Cho phép người dùng mới bỏ qua đăng nhập tại `LoginFragment` để trải nghiệm học thử flashcard, làm quiz, tra cứu từ vựng mà không bị rào cản.

### 2.2. Phía Backend Server (`LearningE_Server`)
- **Ngôn ngữ & Framework:** Java 21, Spring Boot 4.1.2, gRPC Java 1.70, Gradle multi-module (8 modules).
- **Cơ chế Edge Gateway (`edge` - Tuấn phụ trách):**
  - Cổng tiếp nhận duy nhất từ phía App trên port `50051`.
  - Chuỗi Interceptors bảo vệ: Metadata scrub → Request ID → Client Version → Deadline Cap → IP Rate Limit → Token Authenticator → Payload Size Limit.
  - Phân luồng gRPC tự động đến 5 dịch vụ nghiệp vụ nội bộ.
- **Dịch vụ Xác thực (`auth` - Tuấn phụ trách):**
  - Quản lý tài khoản, mã hóa mật khẩu PBKDF2-HMAC-SHA256 (120,000 vòng).
  - Progressive lockout (khóa tài khoản tạm thời theo cấp số nhân khi đăng nhập sai nhiều lần).
  - Opaque Token 256-bit an toàn, lưu bản băm SHA-256 trên SQLite `auth.db`.
- **Triển khai & Vận hành (`deploy` - Tuấn phụ trách):**
  - Hỗ trợ triển khai linh hoạt qua Docker Compose:
    * `docker-compose.yml`: Cụm 6 containers riêng biệt cho production/dev.
    * `docker-compose.small.yml`: Chế độ all-in-one gói gọn 1 JVM cho VPS nhỏ (2GB RAM).
    * `docker-compose.tls.yml`: Caddy Reverse Proxy tự động cấp phát chứng chỉ SSL/TLS.
