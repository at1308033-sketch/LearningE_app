# Quản lý Rủi ro và Phụ thuộc Kỹ thuật (Risks & Dependencies)

> **Mã tài liệu:** AUDIT-03  
> **Người thực hiện:** Phan Anh Tuấn (AI-TEAM)  
> **Ngày lập:** 01/12/2026  
> **Căn cứ:** `D:\Dowload\script.md` & `PROJECT-PLAN.md`  

---

## 1. Bảng Quản trị Rủi ro Kỹ thuật

| STT | Rủi ro tiềm ẩn | Mức độ | Khả năng xảy ra | Phương án phòng ngừa & Xử lý đã triển khai |
|---|---|---|---|---|
| **R-01** | Người dùng mất kết nối Internet khi đang làm bài học | Cao | Cao | **Kiến trúc Offline-First**: Toàn bộ từ vựng, flashcard, thuật toán tính điểm và SQLite đều chạy trực tiếp trên máy. Không có cuộc gọi mạng nào chặn luồng làm bài. |
| **R-02** | Khách trải nghiệm (Guest) bị mất tiến độ học khi gỡ app | Trung bình | Trung bình | **Cảnh báo rõ ràng**: Banner tại màn hình Hồ sơ (`MeFragment`) nhắc người dùng tạo tài khoản để đồng bộ đám mây và lưu chuỗi ngày dài hạn. |
| **R-03** | Khởi động lại điện thoại làm mất lịch nhắc nhở học hàng ngày | Cao | Cao | **Tự khôi phục lịch trình**: Triển khai `BootReceiver` lắng nghe intent `ACTION_BOOT_COMPLETED` để tự động đặt lại `AlarmManager` ngay khi hệ điều hành khởi động xong. |
| **R-04** | Tràn bộ nhớ / Giật lag khi danh sách từ vựng quá lớn | Trung bình | Thấp | **Tối ưu truy vấn Room / SQLite**: Sử dụng phân trang và giới hạn truy vấn (`LIMIT 50` khi tìm kiếm), dùng `RecyclerView` tái sử dụng view và bộ nạp bất đồng bộ `AppExecutors.dbRead()`. |
| **R-05** | Máy người dùng thiếu gói giọng đọc tiếng Anh (TTS unavailable) | Trung bình | Trung bình | **Bắt lỗi nhẹ nhàng (Graceful Fallback)**: `TtsHelper` kiểm tra kết quả khởi tạo TextToSpeech, nếu thiếu dữ liệu ngôn ngữ sẽ hiển thị thông báo hướng dẫn tải gói giọng đọc thay vì gây văng ứng dụng (crash). |
| **R-06** | Lỗi tấn công dò quét mật khẩu (Brute-force) phía máy chủ | Cao | Trung bình | **Khóa tài khoản lũy tiến (Progressive Lockout)**: Dịch vụ `auth` phía backend ghi nhận số lần thất bại, tự động tăng thời gian khóa tài khoản theo cấp số nhân (từ 60s đến 1 giờ). |
| **R-07** | Rò rỉ thông tin cá nhân hoặc secret khi biên dịch mã nguồn | Nghiêm trọng | Thấp | **Ký số bảo mật & Gitignore**: Keystore phát hành (`*.jks`), biến môi trường mật khẩu và tệp cấu hình máy chủ (`local.properties`) đều nằm ngoài Git. Bản Release áp dụng R8 ProGuard làm rối mã và gỡ bỏ log nhạy cảm. |

---

## 2. Các Phụ thuộc Cốt lõi (Core Dependencies)

1. **Android Framework Core:**
   - AndroidX Navigation Component SafeArgs (Điều hướng an toàn kiểu dữ liệu).
   - Material Design 3 Components (Hệ thống thiết kế chuẩn Google).
   - SQLite Native Driver / Android Framework DB (Lưu trữ cục bộ bền vững).
   - TextToSpeech Engine (Âm thanh phát âm bản ngữ).
   - AlarmManager & BroadcastReceiver (Nhắc nhở tự động không tốn pin).

2. **Backend Server Core:**
   - gRPC Java 1.70 & Protocol Buffers (Giao thức truyền thông nhị phân siêu nhẹ).
   - Spring Boot 4.1.2 & SQLite JDBC (Lưu trữ xác thực cục bộ trên server).
   - Docker & Docker Compose (Đóng gói và phân phối hạ tầng một chạm).
