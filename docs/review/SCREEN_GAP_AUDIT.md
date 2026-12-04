# SCREEN GAP AUDIT — các màn hình còn lại so với UI-UX-SPECIFICATION

- **Task**: T-204 · **Vai trò**: QA (L3, phase 5) · **Ngày**: 2026-12-04
- **Chuẩn đối chiếu**: `docs/engineering/UI-UX-SPECIFICATION.md` — bảng SCR dòng 451–497, "Bố cục chi tiết màn hình mới" 500–568, trạng thái online/pixel 570–625.
- **Phạm vi**: SCR-19, 20, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 13, 18. Mã: `app/src/main/java/com/learninge/app/ui/**`, `res/layout/**`, `domain/**`, `res/values/strings.xml`.
- **Phương pháp**: audit tĩnh, chỉ đọc — không sửa code, không chạy Gradle (tránh khoá build). Bằng chứng là `file:dòng`, không phải kết quả chạy test. Rủi ro còn lại: hành vi runtime/a11y thực tế chưa được xác nhận trên thiết bị.
- **Loại trừ đã chốt (không tính là gap)**: JSON import/export → Won't (CR-006 §5 C6, CSV-only); Dark mode → Won't; SCR-16/17 (ngữ pháp) → Won't.

## 1. Tổng hợp

| SCR | Tên | Trạng thái | Gap chính | Mức | Bằng chứng |
|---|---|---|---|---|---|
| SCR-19 | Chi tiết bộ | **PARTIAL** | Lỗi tải chỉ hiện tiêu đề, không có nút "Thử lại"; không có indicator khi tải | P1 (lỗi) / P2 (loading) | `ui/deck/DeckDetailFragment.java:103-106`; `res/layout/fragment_deck_detail.xml` (không có `pi_*`) |
| SCR-20 | Thêm/sửa từ | **PARTIAL** | Nhãn "Cách đọc" cố định, không đổi theo ngôn ngữ (IPA / kana-romaji / Pinyin / Romaja) | P2 | `res/values/strings.xml:260`; không có string IPA/kana/Pinyin/Romaja |
| SCR-26 | Bộ của tôi | **PARTIAL** | Không có trạng thái rỗng ("Bạn chưa có bộ từ nào" + "Tạo bộ đầu tiên"); không loading | P2 | `ui/deck/MyDecksFragment.java:63-78` chỉ xử lý ok/lỗi; không có string tương ứng |
| SCR-27 | Tạo/sửa bộ | **DONE** | — | — | `ui/deck/DeckEditFragment.java:58-59,82-88`; `strings.xml:251` |
| SCR-28 | Xem trước import | **PARTIAL** | Bảng "5 dòng đầu" chỉ 2 cột (thiếu Cách đọc); tiến trình không xác định, không hiện "Đang nhập… N%" | P2 | `ui/deck/ImportFragment.java:98-106,77-80`; `fragment_import.xml:26-31`; `ImportViewModel.java:45-60` |
| SCR-29 | Export | **MISSING** | Không có bottom sheet; bấm Export mở thẳng SAF `CreateDocument("text/csv")`. Chấp nhận được vì CR-006 đã bỏ JSON | P2 (sai spec, không chặn demo) | `ui/deck/DeckDetailFragment.java:38-39,121-123`; `strings.xml:414-415` |
| SCR-30 | Luyện thi | **PARTIAL** | Bản **release không có `exams.json`** → khối đề thi luôn rỗng; debug chỉ có 1 đề 6 câu (spec: 3 kỳ thi, đề 30 câu) | **P1** | `data/db/SeedLoader.java:83-86`; `app/src/debug/assets/seed/exams.json` (1 test/6 câu); `app/src/main/assets/seed/` không có exams.json; `ui/exam/ExamHubFragment.java:89-102` |
| SCR-31 | Làm bài thi thử | **DONE** | — | — | `ui/exam/ExamFragment.java:34-35,58,102,146-152`; `fragment_exam.xml:57-60` (live region) |
| SCR-32 | Kết quả thi thử | **DONE** | Lỗi tải chỉ Snackbar, không retry (P2) | P2 | `ui/exam/ExamResultFragment.java:62-67,76-110` |
| SCR-33 | Tài nguyên chính thức | **DONE** | — | — | `ui/exam/ExamResourcesFragment.java:41-62`; `strings.xml:402,407` |
| SCR-34 | Bảng xếp hạng tuần | **DONE** | Không skeleton 5 dòng; thanh "Bạn" thiếu `role=status`/live region | P2 | `ui/leaderboard/LeaderboardFragment.java:53-125`; `RankAdapter.java:67`; `fragment_leaderboard.xml` |
| SCR-35 | Trạng thái đồng bộ | **DONE** | — | — | `ui/me/SyncFragment.java:43,51-73`; `fragment_sync.xml:59` |
| SCR-36 | Thiết bị đăng nhập | **DONE** | (không có trong bảng spec; đối chiếu pattern chung) | — | `ui/me/SessionsFragment.java:39-40,49-55,65-105` |
| SCR-13 | Quiz | **DONE** | — | — | `ui/practice/QuizFragment.java:88-105,148-183,272,319-339`; `QuizViewModel.java:105-106` |
| SCR-18 | Tra từ (Could) | **PARTIAL** | Không debounce 250 ms; không filter chip (Kết quả/Yêu thích/Sổ tay); nút tim trong dòng bấm **không làm gì**; không live region số kết quả | **P1** (tim no-op, debounce) / P2 (chip) | `ui/search/SearchFragment.java:43-48,56-64`; `fragment_search.xml`; không có string chip/live region |

**Đếm**: DONE 8 · PARTIAL 6 · MISSING 1 (SCR-29, đã được CR-006 chấp nhận).

## 2. Chi tiết gap theo màn hình

### SCR-18 Tra từ — P1
1. Mỗi ký tự gõ gọi `viewModel.search()` ngay (`SearchFragment.java:56-64`), không debounce 250 ms → truy vấn DB dồn dập, kết quả có thể về lệch thứ tự.
2. `WordAdapter` dựng với `onFavorite` rỗng (`SearchFragment.java:47-48`) nhưng `item_word.xml` vẫn hiện nút tim → control bấm được mà không phản hồi (vi phạm nguyên tắc "không để nút bấm không phản hồi", spec dòng 576).
3. Thiếu 3 filter chip "Kết quả / Yêu thích / Sổ tay" (spec dòng 479) — SCR-18 là **Could**, nên hạ P2.
4. Thiếu live region đọc số kết quả (spec dòng 479).

### SCR-19 Chi tiết bộ — P1
- Nhánh lỗi chỉ `esDeck.setTitle(...)` rồi `return` (`DeckDetailFragment.java:103-106`): không message, không nút "Thử lại" → người dùng kẹt màn hình.
- Không có loading indicator trong `fragment_deck_detail.xml`.
- Đã đúng: 3 nút Học/Quiz/Export, chip "Bộ có sẵn — chỉ đọc", ẩn FAB + menu sửa/xóa cho builtin, empty state riêng cho Yêu thích (`DeckDetailFragment.java:111-131`, `strings.xml:253`).
- Export đi thẳng SAF thay vì sheet SCR-29 — chấp nhận theo CR-006 (CSV-only).

### SCR-26 Bộ của tôi — P2
- `render()` chỉ rẽ nhánh ok/lỗi (`MyDecksFragment.java:65-77`); không có nhánh danh sách rỗng và không có string empty → khung `#scr-26-empty` của spec không dựng được. Thực tế hiếm gặp vì bộ "Yêu thích" luôn được chèn đầu (`DeckService.java:81-84,108`).
- Không loading indicator.
- Đã đúng: segmented "Chủ đề có sẵn / Bộ của tôi" (`fragment_learn.xml:53-58,181-182`, `LearnFragment.java:74`), nút Import/Tạo bộ (`fragment_my_decks.xml:19-35`), Yêu thích ghim đầu + icon tim + màu Bộ từ + khoá chỉ đọc (`DeckAdapter.java:47-75`).

### SCR-28 Xem trước import — P2
- Bảng 5 dòng đầu chỉ in `term — meaning` (`ImportFragment.java:98-106`), spec yêu cầu 3 cột Từ | Cách đọc | Nghĩa (dòng 536).
- Progress là `indeterminate="true"` (`fragment_import.xml:26-31`), không có trạng thái % (`ImportViewModel` không phát progress) — spec yêu cầu "Đang nhập… 60%".
- Đã đúng: 3 stat card, danh sách lỗi theo dòng (tối đa 20 + "… và N dòng"), dropdown bộ đích, nút "Nhập N từ", empty state lỗi định dạng + quay lại (`ImportFragment.java:56-96`).

### SCR-30 Luyện thi — P1 (dữ liệu, không phải UI)
- `SeedLoader` chỉ nạp đề khi asset có `exams.json` (`SeedLoader.java:83-86`). File này **chỉ tồn tại ở `app/src/debug/assets/seed/`**; `app/src/main/assets/seed/` chỉ có `languages.json` + `decks/` → bản release không có đề, mọi nhóm chỉ còn bộ từ, `tv_no_content` hiện cho khối đề.
- Debug seed: 1 đề (E01, TOEIC Part 5) 6 câu; spec yêu cầu 3 kỳ thi, đề 30 câu/20 phút (dòng 545).
- Đã đúng: 3 thẻ kỳ thi theo tag, dòng bộ từ chỉ đọc, dòng đề có "Bắt đầu/Tiếp tục" + điểm cao nhất, lịch sử thi, tài nguyên, chú thích nguồn đề (`ExamHubFragment.java:71-118`, `fragment_exam_hub.xml:42-105`).

### SCR-34 / SCR-32 / SCR-29 — ghi nhận nhỏ
- SCR-34: đủ hero, tuần, đếm ngược cập nhật mỗi phút, "Dữ liệu đã lưu · Cập nhật lúc …", empty state tuần mới/offline, pinned bar, a11y mỗi dòng (`LeaderboardFragment.java:53-125`). Thiếu skeleton và live region thanh ghim.
- SCR-32: đủ vòng điểm, ghi chú "Điểm luyện tập…", danh sách câu mở rộng giải thích, Làm lại. Nhánh lỗi chỉ Snackbar.
- SCR-29: bottom sheet không tồn tại; nếu rubric chấm đúng màn hình này thì ghi nhận là thiếu, nhưng CR-006 đã chốt CSV-only nên không cần làm lại.

## 3. Top 5 việc nên làm trước

1. **SCR-18 (P1)** — thêm debounce 250 ms và bỏ/vô hiệu nút tim trong dòng kết quả (hoặc nối vào `deckService().toggleFavorite`); thêm live region số kết quả. Đây là control bấm không phản hồi + tải DB mỗi phím.
2. **SCR-30 (P1)** — đưa `exams.json` vào `app/src/main/assets/seed/` (hoặc chấp nhận demo chỉ ở bản debug và ghi rõ trong BUILD_REPORT), bổ sung đủ 3 đề theo spec để rubric "đề thi thử" không rỗng khi cài release.
3. **SCR-19 (P1)** — nhánh lỗi dùng `EmptyStateView.setMessage` + `setAction(R.string.common_retry, …)`; thêm `LinearProgressIndicator` khi tải.
4. **SCR-28 (P2)** — bảng xem trước 3 cột (thêm reading) và tiến trình xác định kèm "Đang nhập… N%".
5. **SCR-26 + SCR-20 + SCR-34 (P2)** — empty state "Bạn chưa có bộ từ nào"; nhãn "Cách đọc" theo ngôn ngữ (IPA/kana/Pinyin/Romaja); skeleton 5 dòng + `accessibilityLiveRegion` cho thanh "Bạn".

## 4. Ghi chú cho QA/test
- Mỗi gap trên cần một test case truy vết (QA-R1): lỗi tải SCR-19/34/35, empty SCR-26, import sai định dạng SCR-28, release không có đề SCR-30, debounce + tim no-op SCR-18.
- Chưa chạy `.aiteam/aiteam qa`/Playwright: đây là app Android native, kiểm chứng UI cần thiết bị/emulator — nằm ngoài phạm vi audit tĩnh này; đề xuất đưa vào S5 khi có build cài được.
