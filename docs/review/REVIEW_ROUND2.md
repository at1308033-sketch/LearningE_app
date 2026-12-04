# REVIEW ROUND 2 — T-203 (SCR-13 Quiz + SCR-22 Tôi)

- **Phạm vi:** 4 commit trên `feat/complete-screens-and-features`
  `b2d8625` (keystore guard) → `5369927` (SCR-22) → `8055f5b` (SCR-13 domain) → `72329a6` (SCR-13 UI)
- **Người review:** CODE_REVIEWER (kiêm SECURITY) · phase 5 · lane L3
- **Tính chất:** read-only. Không sửa code, không đặt `STATUS: APPROVED`, không chuyển phase.
- **Căn cứ:** BR-005/006/020–025/030/040/059/073/077, UI-UX spec SCR-13/SCR-22, GRPC-API EP-04/EP-06/EP-10, `DECISIONS`.

## Kết luận: **REVISE**

1 Blocker, 3 Major, 6 Minor, 2 Nit. Không có lỗi bảo mật trực tiếp (secret/PII trong log); rủi ro chính là **dữ liệu người dùng còn lại trên máy** khi dọn dẹp cục bộ thất bại sau khi đã xoá token/phiên.

## Findings

| # | Mức | Vị trí | Vấn đề | Kịch bản lỗi | Đề xuất |
|---|---|---|---|---|---|
| B-1 | **Blocker** | `QuizFragment.java:331`; `QuizGenerator.java:232-246`; `QuizViewModel.java:121-122` | Nút "Kiểm tra" của REORDER chỉ bật khi `placed.size() >= 2`, nhưng generator có thể tạo câu REORDER chỉ có **1 token**; không có nút bỏ qua | Người dùng thêm từ "hello" với `example = "Hello"` (`DeckRules.java:36` cho phép độ dài 0..300) hoặc import CSV tương tự → quiz sinh câu REORDER 1 chip → không bao giờ bật được nút → không thể hoàn thành quiz, luật làm không được lưu (BR-023), buộc phải thoát | Tính `total = bank.size() + placed.size()` lúc render và bật nút khi `!answered && !placed.isEmpty() && bank.isEmpty()`; hoặc loại REORDER 1 token trong generator/fallback sang dạng khác. Thêm test cho 1 token và N token |
| B-1b | **Major** (cùng chỗ) | `QuizFragment.java:331` | Với câu 3+ token, nút bật khi mới xếp 2 token → người dùng có thể nộp sớm, bị chấm sai dù còn token trong kho | Câu "The cat sleeps." (3 token): đặt 2 token, nút sáng, bấm → `submitOrder` ghép 2 token → sai | Dùng cùng điều kiện `bank.isEmpty()` ở trên |
| M-1 | **Major** | `MeViewModel.java:219-220`; `SyncManager.java:57-66,85-103` | `requestLogout()` gọi thẳng `syncManager().syncOnce()`, bỏ qua khoá `isRunning`; `syncOnce()` không tự giữ khoá | Đồng bộ nền đang chạy (sau khi kết thúc quiz → `SyncScheduler.onActivityFinished`) → người dùng mở Tôi và đăng xuất: hai lượt `exchange()` chạy song song, cùng cursor/`deviceId`; `SyncRepository.applyPush/applyPull` và `SyncManager.syncOnce().finish()` (ghi `sync_state`) ghi đè lẫn nhau, cursor/pending có thể lệch; đây là vi phạm trực tiếp "tối đa 1 lần đồng bộ chạy cùng lúc" của BR-077 | Thêm `runExclusive()`/`syncNow()` trong `SyncManager` dùng chung `synchronized`/`isRunning` (hoặc `requestSync` + chờ `status == IDLE`) và cho `requestLogout` dùng API đó; test 2 lời gọi đồng thời |
| M-2 | **Major** | `AuthService.java:77-87,111-126`; `MeViewModel.java:245-253`; `MeFragment.java:200-207,562-569` | Xoá token + `session.signOut()` **trước** khi xoá dữ liệu cục bộ; `write()` nuốt `SQLException` thành `Result`; logout luôn về màn đăng nhập kể cả khi xoá cục bộ lỗi | Sau khi server xoá tài khoản/đăng xuất, ghi CSDL cục bộ lỗi (đầy đĩa/hỏng DB) → hàng `users` + toàn bộ dữ liệu (kể cả `dirty = 1`) còn trên máy, không còn phiên/token để thử lại; riêng EP-10 server đã xoá vĩnh viễn nên dữ liệu mồ côi vĩnh viễn. Trái BR-005 ("app xoá dữ liệu trên máy sau khi server thành công") và BR-073 | Xoá cục bộ trong **một giao dịch** rồi mới `tokens.clear()`/`signOut()`; nếu xoá lỗi thì giữ phiên và báo lỗi có nút thử lại (hoặc ghi `pending_cleanup` bền vững để thử lại lần sau). Với EP-10 cần tombstone/retry vì server không thể hoàn tác. Huỷ nhắc học ngay trong nhánh thành công |
| m-1 | Minor | `QuizViewModel.java:121-122`; `QuizGenerator.java:291-352` | UI truyền `pool` làm cả `distractors`, nên nhánh "thiếu thì lấy cùng cấp độ" của BR-024 không bao giờ có dữ liệu | Chủ đề có 2–3 từ → mỗi câu trắc nghiệm chỉ có 2–3 lựa chọn thay vì 4; BR-024 yêu cầu 3 từ nhiễu, thiếu thì lấy cùng cấp độ | Truyền thêm từ cùng `level` từ kho chung vào `distractors` (DeckService/WordDao), hoặc gộp pool chủ đề + pool cùng cấp |
| m-2 | Minor | `QuizGenerator.java:221-230,254-267` | Khi `example` rỗng/không chứa `term`, `fillPrompt()` trả về **nghĩa tiếng Việt**, nên câu FILL không có chỗ trống | Từ "hello" không có example → câu FILL hiện "xin chào" nhưng UI ghi "Điền từ còn thiếu vào chỗ trống" (`strings.xml:516,518`) → người dùng không biết phải điền gì | Chỉ sinh FILL khi tìm thấy `BLANK`; nếu không, fallback sang dạng khác (hoặc hiển thị rõ "Dịch sang tiếng Anh") |
| m-3 | Minor | `SetupFragment.java:59-67,280-291` | Callback quyền trả về khi `getView() == null` **trước** khi reset `awaitingReminderPermission`; lambda `dbWrite` dùng `requireActivity()`/`requireContext()` sau khi có thể đã detach, không bắt `SQLException` | Xoay màn hình đúng lúc đang xin quyền → cờ kẹt `true`, bước 3 không xin lại quyền. Xoay/thoát đúng lúc ghi CSDL → `IllegalStateException` trên luồng `dbWrite` (crash); DB lỗi → exception không được bắt | Reset cờ trước khi kiểm tra view; lấy `applicationContext`/`Activity` trước khi vào lambda và kiểm tra `isAdded()`; bọc `try/catch SQLException` và báo lỗi |
| m-4 | Minor | `SettingsDao.java:67-76` | `preferencesChanged()` gọi `level.equals(...)` khi `level == null` → NPE; `updatePreferences()` im lặng không làm gì nếu chưa có hàng `user_settings` (update 0 dòng) | `findSettings()` trả null/level null do dữ liệu cũ hỏng → đổi cài đặt làm crash luồng ghi; tài khoản thiếu hàng settings → đổi cấp độ/mục tiêu không được lưu | Dùng `Objects.equals(level, cursor.getString(0))`; dùng `insertWithOnConflict`/upsert trước khi update |
| m-5 | Minor | `fragment_quiz.xml:86,122,134,167,235,244` | Mojibake UTF-8 hai lần (`Nghe vÃ chá»n...`, `ÄÃ¡p Ã¡n...`) trong `tools:text` và comment, do commit `72329a6` | Chỉ ảnh hưởng preview/Android Studio, không lộ ra runtime (text thật lấy từ `strings.xml`), nhưng file đã bị hỏng encoding | Sửa lại chuỗi đúng hoặc bỏ `tools:text`; thêm kiểm tra encoding vào CI |
| m-6 | Minor | `MeViewModel.java:216-218` | `SQLException` khi đếm pending bị coi là `pending = 0` → bỏ qua cảnh báo mất dữ liệu | DB lỗi lúc đăng xuất → người dùng thấy hộp thoại xác nhận thường và có thể mất bản ghi `dirty` mà không được cảnh báo | Coi lỗi đếm là "không xác định" và hiển thị cảnh báo an toàn (hoặc chặn đăng xuất kèm thông báo) |
| n-1 | Nit | `MeFragment.java:198-499` | "Ở lại" chỉ được `requestFocus()`, không đặt làm nút mặc định thực sự | BR-073 yêu cầu "Ở lại" là mặc định; bàn phím/Enter có thể kích hoạt nút khác tuỳ thiết bị | `setOnShowListener` + `getButton(NEGATIVE).setDefaultButton()` (hoặc tương đương) |
| n-2 | Nit | `ReminderScheduler.java:29-32` | Tên/mô tả NotificationChannel hard-code tiếng Việt, không qua `strings.xml` | Khi thêm ngôn ngữ, tên kênh không dịch được | Chuyển sang string resource (kênh tạo 1 lần nên cần phiên bản hoá nếu đổi tên) |

## Bằng chứng kiểm chứng

### 1. Unit test (chạy lại, phá cache UP-TO-DATE)
```
PS> .\gw.ps1 testDebugUnitTest --rerun
BUILD SUCCESSFUL in 4s
33 actionable tasks: 2 executed, 31 up-to-date

suites=26 tests=122 failures=0 errors=0 skipped=0
```
Nguồn số liệu: `app/build/test-results/testDebugUnitTest/TEST-*.xml` (đọc sau lần chạy). Không sửa kỳ vọng test nào.

### 2. Build + keystore guard (`b2d8625`)
```
root keystore exists: False
app keystore exists: False
PS> .\gw.ps1 packageDebug --rerun
BUILD SUCCESSFUL in 2s
```
→ Guard `if (file("${rootDir}/debug.keystore").exists())` hoạt động: không có keystore vẫn build được, không còn phụ thuộc file bị `.gitignore`.

### 3. Tái hiện B-1 (jshell, classpath `app/build/intermediates/javac/debug/.../classes`)
Kịch bản 6 từ, `example = "Hello"`:
```
count=10
REORDER tokens=1 answer='Hello'
REORDER tokens=1 answer='Hello'
```
Kịch bản 3 từ có câu 3 token:
```
REORDER tokens=3 tokens=[cat, sleeps., The]
```
→ Xác nhận generator tạo được REORDER 1 token; `QuizFragment` không có nhánh nào bật nút cho trường hợp này.

### 4. Chưa chạy được
- **Instrumentation test**: máy này không có `adb`/emulator (`adb not found`). Các lớp `AuthSessionsTest`, `SyncManagerTest`, `DaoContractTest`, `AccountRepositoryTest` có trong repo nhưng **chưa được chạy** trong phiên review này.
- UI thật: TalkBack, xoay màn hình, TTS, Doze/AlarmManager, EP-04/EP-10 trên server thật.

## Đánh giá test

**Đã có (122 test, pass):**
- `QuizGeneratorTest` 16 test: BR-020 (số câu/5 dạng), BR-024 (nhiễu cùng deck/cùng cấp), FILL thay `BLANK`, không sinh câu/rỗng.
- `AnswerCheckerTest` 5 test: BR-022/BR-025 (FILL strip + ignore case, REORDER collapse, MCQ/LISTEN khớp chính xác).
- `ReminderRulesTest` 3 test: BR-030 (`learnedToday < goal` hoặc còn thẻ đến hạn).
- `AccountRulesTest` 8 test: gồm `checkProfile` mới.

**Thiếu (đề nghị bổ sung trước khi ACCEPT):**
- REORDER 1 token và điều kiện bật nút "Kiểm tra" (UI/handler) — chính là B-1.
- `AuthService.logout()/deleteAccount()`: thứ tự token/session vs. xoá cục bộ, nhánh `SQLException`, BR-073 pending/offline — M-2.
- `MeViewModel.requestLogout()`: đồng bộ đồng thời với `requestSync` (BR-077) — M-1.
- `SettingsDao.updatePreferences`: chỉ `dirty` khi level/goal đổi; BR-030 không đồng bộ giờ nhắc — m-4.
- `SetupFragment` callback quyền + ghi CSDL trên luồng nền — m-3.
- `ReminderReceiver`/`BootReceiver` end-to-end (kênh, quyền, `goAsync().finish()`).

## Góc nhìn bảo mật (SECURITY)

- **Rủi ro chính:** M-2 — PII (từ vựng, tiến độ, lịch sử học, `dirty`) còn lại trên thiết bị sau khi tài khoản đã bị xoá/đăng xuất mà không có đường thử lại.
- **Đã kiểm tra, đạt:**
  - `allowBackup="false"` + `data_extraction_rules.xml` loại toàn bộ `root/database/sharedpref/file` (NFR-S4).
  - `network_security_config` chặn cleartext; release luôn `GRPC_TLS = true` (NFR-S12); debug cleartext chỉ cho emulator/host LAN khai báo (`PlaintextPolicy`, 2 test pass).
  - Không có secret/PII trong code/log; mật khẩu release đọc từ Gradle property, debug keystore không commit.
  - `ReminderReceiver` `exported="false"`; `BootReceiver` `exported="true"` chỉ nhận `BOOT_COMPLETED` (broadcast hệ thống được bảo vệ).
- **Lưu ý:** `TokenStore` vẫn là SharedPreferences (theo BR-004) — chấp nhận được nhờ `allowBackup=false`, nhưng không mã hoá; nếu threat model yêu cầu at-rest encryption thì cần task riêng.

## Điểm tốt

- BR-030 làm đúng hướng: prefs `setup` dùng chung `ReminderScheduler`/`ReminderReceiver`/`MeViewModel`; `ensureReminder` đồng bộ prefs + alarm với CSDL và hạ `reminder = false` khi thiếu quyền; `ReminderReceiver` dùng `ReminderRules` + `goAsync().finish()`.
- `buildOptions` đã cài đủ thứ tự ưu tiên BR-024 (cùng deck → cùng level → khác), loại trùng term/meaning.
- `MeFragment` dismiss đủ 3 dialog trong `onDestroyView`; `QuizViewModel.onCleared()` gỡ `handler` callback.
- `MeFragment.openLogin()` huỷ nhắc học đúng BR-073 (trên nhánh thành công).
- Guard keystore `b2d8625` sửa đúng lỗi CI, có kiểm chứng build.

## Chưa kiểm chứng / câu hỏi mở

- BR-020 khi chủ đề **chưa có từ nào đã học**: code trả `min(size, poolSize)` (mỗi từ 1 câu) thay vì `2 × số từ`. Cách hiểu này hợp lý nhưng lệch câu chữ "2 × số từ"; cần BA xác nhận, không chặn review.
- `deleteAccount_removesEveryRowOfUserAndNothingElse` (instrumentation) chứng minh cascade đúng, nhưng **không** chứng minh thứ tự token/session vs. xoá cục bộ (M-2).
- Chưa đo hiệu năng `QuizGenerator` với chủ đề lớn (mỗi câu quét toàn bộ `noise`); với ~vài trăm từ vẫn ổn, chỉ là điểm cần theo dõi.

## Điều kiện để ACCEPT (vòng sau)

1. Sửa B-1/B-1b và có test cho REORDER 1 token + nộp đủ token.
2. Sửa M-1 (dùng khoá đồng bộ chung) và M-2 (xoá cục bộ trước khi mất phiên, có retry).
3. Bổ sung test cho các nhánh trên; chạy được instrumentation trên emulator.
4. Các Minor còn lại có thể theo dõi ở `KNOWN_ISSUES` nếu được PM đồng ý.
