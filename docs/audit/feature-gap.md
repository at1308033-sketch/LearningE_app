# Bảng Đối chiếu Tính năng (Feature Gap Analysis)

> **Mã tài liệu:** AUDIT-02  
> **Người thực hiện:** Phan Anh Tuấn (AI-TEAM)  
> **Ngày lập:** 01/12/2026  
> **Căn cứ:** `D:\Dowload\script.md` & `PROJECT-PLAN.md`  

---

## 1. Chu trình Vòng lặp Học tập (Growth Loop)

| Giai đoạn trong Chu trình | Trạng thái | Đánh giá hiện trạng trong Codebase | Định hướng tối ưu |
|---|---|---|---|
| **1. Discover (Khám phá)** | `Đã có` | Hỗ trợ **Guest Mode**: Mở app vào thẳng Trang chủ, lướt xem 12 chủ đề từ vựng A1 mà không bắt buộc đăng nhập trước. | Duy trì trải nghiệm không rào cản. |
| **2. Start Learning (Bắt đầu học)** | `Đã có` | 1-chạm vào học Flashcard hoặc Quiz chủ đề từ danh sách hoặc từ Trang chủ. | Tự động gợi ý bộ từ đến hạn ôn tập (Leitner). |
| **3. Practice (Luyện tập)** | `Đã có` | Flashcard Leitner 5 hộp + Quiz trắc nghiệm + Nút nghe phát âm TTS trực tiếp trên câu hỏi. | Bổ sung thêm các dạng bài tập sắp xếp từ, nghe chép chính tả khi mở rộng. |
| **4. Feedback (Phản hồi)** | `Đã có` | Phản hồi đúng/sai tức thì + Thẻ giải thích đáp án (Explanation Card) hiển thị nghĩa đúng, phiên âm và ví dụ ngữ cảnh (Contextual Example). Giãn cách thời gian chuyển câu khi sai lên 3s để người học kịp đọc. | Cực kỳ tích cực cho tâm lý người học, không tạo cảm giác phán xét. |
| **5. Progress (Tiến độ)** | `Đã có` | Màn hình `SessionResultFragment` hiển thị tổng kết XP, số từ thăng/hạ hộp Leitner, chuỗi ngày streak trước/sau. | Dữ liệu được lưu trữ an toàn trong SQLite local. |
| **6. Motivation (Động lực)** | `Đã có` | Tích lũy XP, duy trì Streak (ngọn lửa), Bảng xếp hạng tuần (Leaderboard qua server). | Kích hoạt động lực cạnh tranh lành mạnh. |
| **7. Return (Quay lại app)** | `Đã có` | Hệ thống báo thức `ReminderScheduler` (T-052) gửi thông báo vào 20:00 hàng ngày, click thông báo mở thẳng app. Tự khôi phục sau khi reboot. | Tối ưu nội dung thông báo theo từ vựng sắp quên. |

---

## 2. Đối chiếu Theo 6 Nhóm Chức năng Mục tiêu (`script.md`)

### Nhóm 1: User Experience (Trải nghiệm người dùng)
- `Guest Mode và Authentication`: **Hoàn thành**. Tách biệt rõ quyền lợi của khách và tài khoản.
- `Onboarding`: **Hoàn thành** tại `SetupFragment` (chọn mục tiêu, thời gian, trình độ).
- `Home Dashboard`: **Hoàn thành** tại `HomeFragment` (thống kê tiến độ học, streak, lối tắt học nhanh).
- `Navigation`: **Hoàn thành** với 5 tab rõ ràng, ẩn tab ở các màn hình làm bài tập con.

### Nhóm 2: Learning Experience (Trải nghiệm học tập)
- `Vocabulary & Flashcards`: **Hoàn thành** (12 bộ từ vựng gốc + TTS + ví dụ ngữ cảnh).
- `Spaced Repetition (Lặp lại ngắt quãng)`: **Hoàn thành** (Leitner 5 hộp, thuật toán tính ngày đến hạn).
- `Quiz & Exercise`: **Hoàn thành** (Trắc nghiệm 4 lựa chọn, tính điểm, tự động phân phối đáp án).
- `Learning Result`: **Hoàn thành** (Màn hình tổng kết chi tiết).

### Nhóm 3: Engagement (Tạo động lực)
- `XP & Level`: **Hoàn thành** (Cơ chế tính XP theo hoạt động học và cap tối đa hàng ngày tránh cày cuốc).
- `Streak & Daily Goal`: **Hoàn thành** (Thuật toán tính chuỗi ngày qua nửa đêm, xử lý múi giờ VN).
- `Notification & Reminder`: **Hoàn thành** (AlarmManager setInexactRepeating + BootReceiver).

### Nhóm 4: Personalization (Cá nhân hóa)
- `User Profile`: **Hoàn thành** tại `MeFragment` (đổi mật khẩu, xem phiên đăng nhập, tùy chỉnh nhắc học).
- `Dark Mode`: **Hoàn thành** (Giao diện hỗ trợ Material 3 Dark theme).

### Nhóm 5: System Quality (Chất lượng hệ thống)
- `Offline & Network Handling`: **Hoàn thành** (Offline-first, tự động chuyển đổi trạng thái mạng).
- `Data Synchronization`: **Có một phần** (Backend Sync Service sẵn sàng, app hỗ trợ đẩy kéo dữ liệu).
- `Security & Permission`: **Hoàn thành** (PBKDF2 băm mật khẩu, không lưu mật khẩu thô, mã hóa token).
- `Release Deployment`: **Hoàn thành** (Release APK v1.0.0 đã build và ký số với R8 minify).
