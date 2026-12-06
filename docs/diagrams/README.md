# Sơ đồ UML của LearningE

Các sơ đồ được vẽ bằng draw.io (tệp `.drawio`, mở bằng draw.io desktop hoặc app.diagrams.net); ảnh `.png` được xuất từ chính tệp `.drawio` — sau khi sửa, xuất lại bằng File → Export as → PNG.

## Use case

| File | Nội dung |
|---|---|
| `usecase/uc-00-tong-quat.drawio` | Sơ đồ use case tổng quát — LearningE. |
| `usecase/uc-01-tai-khoan.drawio` | Use case: Tài khoản và phiên đăng nhập. |
| `usecase/uc-02-hoc-tu-vung-on-tap.drawio` | Use case: Học từ vựng và ôn tập. |
| `usecase/uc-03-quiz-thi-thu.drawio` | Use case: Quiz và luyện thi. |
| `usecase/uc-04-bo-tu-import-export.drawio` | Use case: Bộ từ tự tạo, import và export. |
| `usecase/uc-05-tien-do-nhac-hoc-dong-bo.drawio` | Use case: Tiến độ, nhắc học và đồng bộ. |

## Lớp (class)

| File | Nội dung |
|---|---|
| `class/cls-01-model-tai-khoan-tu-vung.drawio` | Lớp mô hình (data.model) — tài khoản, bộ từ, từ vựng và thống kê. |
| `class/cls-02-model-quiz-thi-xp.drawio` | Lớp mô hình (data.model) — quiz, thi thử, XP, bảng xếp hạng và đồng bộ. |
| `class/cls-03-rules.drawio` | Quy tắc nghiệp vụ thuần (domain.rules). |
| `class/cls-04-services.drawio` | Lớp dịch vụ (domain) và phụ thuộc vào Repository, Remote, DAO. |
| `class/cls-05-core-csdl.drawio` | Lớp nền tảng (core) và cơ sở dữ liệu SQLite (data.db). |
| `class/cls-06-remote-grpc.drawio` | Lớp gọi máy chủ qua gRPC (data.remote). |
| `class/cls-07-dong-bo.drawio` | Lớp đồng bộ dữ liệu (sync, SyncRepository và SyncRemote). |
| `class/cls-08-tinh-nang-on-tap.drawio` | Lát cắt dọc tính năng ôn tập thẻ ghi nhớ. |
| `class/cls-09-server-modules.drawio` | Module Gradle và lớp chính của máy chủ LearningE. |

## ERD

| File | Nội dung |
|---|---|
| `erd/erd-00-tong-quan-app.drawio` | ERD tổng quan — 19 bảng SQLite của ứng dụng (learninge.db). |
| `erd/erd-01-tai-khoan-cai-dat-dong-bo.drawio` | ERD tài khoản, cài đặt và đồng bộ (app). |
| `erd/erd-02-tu-vung.drawio` | ERD từ vựng: ngôn ngữ, bộ từ, từ, tiến độ thẻ và yêu thích (app). |
| `erd/erd-03-quiz-nhat-ky-xp.drawio` | ERD quiz, nhật ký học và sự kiện XP (app). |
| `erd/erd-04-thi-thu.drawio` | ERD thi thử: đề, câu hỏi, lượt làm và đáp án (app). |
| `erd/erd-05-server-auth-db.drawio` | ERD server — auth.db (SQLite, dịch vụ auth). |
| `erd/erd-06-server-sync-db.drawio` | ERD server — sync.db (SQLite, dịch vụ sync; không khai báo khoá ngoại, user_id là UUID dạng TEXT). |
| `erd/erd-07-server-mongodb.drawio` | ERD server — MongoDB: learninge_content, learninge_game, learninge_insight. |

## Tuần tự (sequence)

| File | Nội dung |
|---|---|
| `sequence/seq-01-dang-ky.drawio` | Đăng ký tài khoản: RegisterFragment → AuthService → RPC Register → lưu phiên trên máy. |
| `sequence/seq-02-dang-nhap.drawio` | Đăng nhập: LoginFragment → AuthService → RPC Login → khóa tăng dần → lưu phiên trên máy. |
| `sequence/seq-03-on-tap-lay-the-cham.drawio` | Ôn tập: lấy thẻ đến hạn và chấm từng thẻ (Leitner). |
| `sequence/seq-04-on-tap-ket-thuc-phien.drawio` | Ôn tập: kết thúc phiên, ghi chuỗi ngày và XP, kích hoạt đồng bộ. |
| `sequence/seq-05-import-csv.drawio` | Nhập CSV: chọn tệp, xem trước, rồi ghi vào bộ từ. |
| `sequence/seq-06-export-csv.drawio` | Xuất CSV: chọn nơi lưu, đọc từ trong bộ, ghi tệp. |
| `sequence/seq-07-thi-thu-lam-bai.drawio` | Thi thử: bắt đầu hoặc tiếp tục lượt thi, lưu từng câu trả lời. |
| `sequence/seq-08-thi-thu-nop-bai.drawio` | Thi thử: nộp bài, chấm điểm, ghi chuỗi ngày và XP trong một giao dịch. |
| `sequence/seq-09-dong-bo.drawio` | Đồng bộ: đẩy thay đổi (Push) rồi kéo thay đổi (Pull) giữa app và máy chủ. |
| `sequence/seq-10-bang-xep-hang.drawio` | Bảng xếp hạng tuần: hiện bản lưu ngay, tải bản mới từ máy chủ (GetWeekly). |
| `sequence/seq-11-cap-nhat-noi-dung.drawio` | Cập nhật nội dung: tải bộ từ và đề thi mới từ máy chủ (GetManifest, GetDecks, GetExams). |
| `sequence/seq-12-nhac-hoc.drawio` | Nhắc học hằng ngày: đặt báo thức, báo thức reo, khởi động lại máy. |
| `sequence/seq-13-server-outbox.drawio` | Máy chủ: ghi sự kiện vào outbox cùng giao dịch, relay chuyển cho dịch vụ nhận. |

## Hoạt động (activity)

| File | Nội dung |
|---|---|
| `activity/act-01-dang-ky.drawio` | Đăng ký tài khoản. |
| `activity/act-02-thiet-lap-lan-dau.drawio` | Thiết lập lần đầu (3 bước). |
| `activity/act-03-dang-nhap-khach-dang-xuat.drawio` | Đăng nhập, chế độ Khách và đăng xuất. |
| `activity/act-04-quen-mat-khau.drawio` | Quên mật khẩu bằng câu hỏi bảo mật. |
| `activity/act-05-hoc-tu-moi.drawio` | Học từ mới bằng flashcard. |
| `activity/act-06-on-tap-leitner.drawio` | Ôn tập thẻ đến hạn (Leitner 5 hộp). |
| `activity/act-07-lam-quiz.drawio` | Làm quiz chủ đề. |
| `activity/act-08-quan-ly-bo-tu.drawio` | Quản lý bộ từ và từ của người dùng. |
| `activity/act-09-import-csv.drawio` | Nhập từ vựng từ tệp CSV. |
| `activity/act-10-export-csv.drawio` | Xuất từ vựng ra tệp CSV. |
| `activity/act-11-thi-thu.drawio` | Làm bài thi thử. |
| `activity/act-12-nhac-hoc.drawio` | Nhắc học hằng ngày. |
| `activity/act-13-dong-bo.drawio` | Đồng bộ dữ liệu với máy chủ. |
| `activity/act-14-bang-xep-hang.drawio` | Xem bảng xếp hạng tuần. |
| `activity/act-15-cap-nhat-noi-dung.drawio` | Cập nhật bộ từ và đề thi từ máy chủ. |

## Trạng thái (state)

| File | Nội dung |
|---|---|
| `state/st-01-the-leitner.drawio` | Trạng thái thẻ học theo Leitner 5 hộp (LeitnerScheduler). |
| `state/st-02-tai-khoan-khoa.drawio` | Trạng thái khóa đăng nhập của tài khoản (máy chủ, LockState). |
| `state/st-03-luot-thi-thu.drawio` | Trạng thái lượt thi thử (ExamService, ExamRules). |
| `state/st-04-ban-ghi-dong-bo.drawio` | Trạng thái một bản ghi đồng bộ trên máy (dirty, deleted). |
| `state/st-05-phien-dang-nhap.drawio` | Trạng thái phiên đăng nhập trên máy (SessionStore, TokenStore). |

## Kiến trúc

| File | Nội dung |
|---|---|
| `architecture/arc-01-thanh-phan.drawio` | Thành phần hệ thống — app Android và máy chủ. |
| `architecture/arc-02-trien-khai.drawio` | Triển khai — docker compose trên VPS (theo deploy/). |
| `architecture/arc-03-goi-ma-nguon.drawio` | Gói mã nguồn của app (com.learninge.app). |
| `architecture/arc-04-ban-do-man-hinh-1.drawio` | Bản đồ màn hình (1/2) — đăng nhập, tab Trang chủ và tab Học. |
| `architecture/arc-05-ban-do-man-hinh-2.drawio` | Bản đồ màn hình (2/2) — tab Luyện tập, Tra từ và Tôi. |
| `architecture/arc-06-mvvm.drawio` | Kiến trúc MVVM của app — View, ViewModel/LiveData, Service, Repository/DAO, Remote gRPC; ServiceLocator, AppExecutors. |
