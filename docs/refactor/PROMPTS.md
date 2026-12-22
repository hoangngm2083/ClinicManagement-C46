# Cách chạy refactor với model nhỏ (Sonnet 5 high)

Mục tiêu: mỗi phiên làm việc chỉ có **một** sub-step, phạm vi hẹp, có lệnh verify rõ ràng, và bạn review
được diff trong vài phút.

---

## 1. Vệ sinh phiên làm việc

- **Một sub-step = một phiên** (`/clear` giữa các sub-step). Context dài làm model trôi khỏi kế hoạch.
- Mỗi phiên bắt đầu bằng: đọc `00-overview.md` (mục 3, 4, 5) + `TRAPS.md` (mục liên quan) + đúng sub-step đó.
- Cuối phiên: build xanh → checkpoint `wip: <sub-step>` → báo cáo → dừng. Không "làm luôn sub-step sau".
- **Chỉ một commit thật cho mỗi bước lớn**: hết bước mới squash các `wip:` lại (TRAPS E1). Đừng để model tự
  squash hay tự viết message của bước — đó là việc bạn làm khi mở PR.
- Không bật chế độ tự động chạy lệnh phá huỷ. Ở bước 1 `docker compose down -v` vô hại (dữ liệu đã xoá hết — D1),
  nhưng từ bước 2 nó xoá `axon-events` = mất event store thật. Lệnh này cùng `git reset --hard` luôn phải hỏi.

## 2. Prompt mẫu (copy, thay phần in hoa)

```
Đọc docs/refactor/00-overview.md (mục 3,4,5), docs/refactor/TRAPS.md (mục A, B, C)
và docs/refactor/01-step1-boundaries-common-docker.md phần "S1.3a".

Chỉ thực hiện S1.3a. Không làm sub-step khác, không sửa gì ngoài phạm vi của nó.

Ràng buộc:
- Dùng git mv khi di chuyển file. Không tạo mới + xoá.
- Không sửa file trong */target/, */bin/, ai-service/venv.
- Không đổi public REST path, không đổi tên field DTO.
- Không xoá/viết lại test cũ; test đổi package thì git mv + sửa import.
- Nếu phát hiện việc cần làm ngoài phạm vi: ghi vào docs/refactor/FINDINGS.md, không sửa.

Khi xong: chạy đúng lệnh verify ghi trong S1.3a, dán output, rồi dừng lại báo cáo
(số file đã di chuyển, va chạm đã xử lý, test pass/fail so với baseline-tests.txt).
Chỉ tạo checkpoint `wip: <sub-step>`. Không squash, không viết commit message của cả bước.
```

Với sub-step có bẫy nặng, thêm một dòng nhắc thẳng:

```
Lưu ý TRAPS C1/C2: ServiceRepView trùng tên class và trùng @Table ở cả hai service —
giữ bản ExaminationFlow (superset), xoá bản Examination. Nếu không xử lý, app chết lúc khởi động.
```

## 2.5. Prompt cho bước 2.5 (bắt buộc dùng bản này)

Bước 2.5 có một bẫy mà model gần như chắc chắn sẽ sập nếu không bị cấm thẳng: freeze store lưu **số dòng**
(TRAPS **B11**), nên sửa file nào có vi phạm đóng băng là rule đỏ ngay dù không thêm vi phạm mới. Phản xạ tự
nhiên của model là ghi lại store cho hết đỏ — làm thế là **xoá cơ chế ratchet một cách im lặng**, và diff chỉ
hiện ra một file store "được cập nhật".

```
Đọc docs/refactor/00-overview.md (mục 3,4,5), docs/refactor/TRAPS.md (mục A, B, E)
và docs/refactor/05-step2.5-layout-read-side-authorization.md — toàn bộ mục 1, 2, 4
và riêng phần "S2.5.X" trong mục 5.

Chỉ thực hiện S2.5.X. Không làm sub-step khác, không sửa gì ngoài phạm vi của nó.

ArchUnit — đọc kỹ, đây là phần dễ làm hỏng nhất:
- KHÔNG BAO GIỜ chạy với -Darchunit.freeze.store.default.allowStoreCreation=true.
- KHÔNG sửa tay, không xoá, không tạo file nào trong src/test/resources/archunit_store/.
- Rule freeze bị đỏ ⇒ chạy lại với `clean` trước (TRAPS B12: class do IDE biên dịch
  trong target/ gây đỏ giả). Vẫn đỏ ⇒ VÁ VI PHẠM CỦA FILE VỪA SỬA, không đụng store.
- Store chỉ được phép CO LẠI. Nếu một file store to ra hoặc có dòng mới: DỪNG, báo cáo.

Ràng buộc:
- Dùng git mv khi di chuyển file. Không tạo mới + xoá.
- Không đổi public REST path, không đổi tên field JSON. Đây là đổi ranh giới nội bộ.
- Giữ nguyên @ProcessingGroup, tên @Table, tên class saga và event (TRAPS B3/B4, C9).
- Không sửa file trong */target/, */bin/, ai-service/venv.
- Không xoá/viết lại test cũ; test đổi package thì git mv + sửa import.
- Nếu phát hiện việc cần làm ngoài phạm vi: ghi vào docs/refactor/FINDINGS.md, không sửa.

Khi xong: chạy đúng lệnh verify ghi trong S2.5.X (luôn có `clean`), dán output, rồi dừng
lại báo cáo: số file đã sửa so với ngưỡng trong bảng 5.1, và `git diff --stat` của thư mục
archunit_store (phải là toàn dòng bị xoá, hoặc trống).
Chỉ tạo checkpoint `wip: S2.5.X`. Không squash, không viết commit message của cả bước.
```

Mẫu đã làm sẵn để model đọc trước khi làm S2.5.2: `clinical/examination` —
`ExaminationReadService` (port/in), `ExaminationReadServiceImpl` (`@PreAuthorize` + vị từ theo dòng),
`ExamViewReader` (mapping dùng chung, không phân quyền), `ExaminationQueryHandler` (mỏng).

## 3. Checklist review sau mỗi sub-step (bạn làm, 3–5 phút)

Review **trước** khi tạo checkpoint, lúc thay đổi còn nằm trong working tree:

1. `git diff --stat` — số file có khớp mô tả sub-step không? Có file lạ (`target/`, `bin/`, `.env`) không?
   Đối chiếu với ngưỡng theo loại thay đổi ở TRAPS **E7** (cơ học: không giới hạn file nhưng 0 file sửa logic).
2. `git status` — có file bị xoá mà đáng lẽ chỉ di chuyển không? (`R` là rename, `D`+`A` là dấu hiệu xấu)
3. Test: số test chạy **không được giảm** so với `baseline-tests.txt`.
4. Với sub-step di chuyển hàng loạt: `find <đích> -name "*.java" | wc -l` khớp số file nguồn.
5. Với sub-step đụng config: mở `application.properties` mới, đối chiếu từng key của các file cũ
   (Quartz, Redis, mail, VNPay, JWT rất dễ rơi).
6. Với sub-step Docker: `docker compose ps` phải `healthy`, không `restarting`.

## 4. Khi build đỏ

- Đỏ vì thiếu 3 flag Maven (TRAPS A3) → thêm flag, **không** sửa code.
- Đỏ vì thiếu jar contract (TRAPS A4) → `install` module thư viện hoặc thêm `-am`.
- Đỏ 2 lần liên tiếp mà nguyên nhân chưa rõ → `git checkout .` (lùi về checkpoint `wip:` gần nhất) và làm lại
  sub-step từ đầu với prompt hẹp hơn. Đừng để model "sửa dần" trên một cây đã hỏng.
  Đây là lý do checkpoint phải đặt sau **mỗi** sub-step: bỏ checkpoint để "cho gọn lịch sử" nghĩa là lần lùi
  nào cũng xoá cả bước.
- Test mới đỏ mà không nằm trong `baseline-tests.txt` → dừng, không checkpoint.

## 5. Sub-step nào nên dùng model mạnh / review kỹ

| Sub-step | Rủi ro | Ghi chú |
|---|---|---|
| S1.1 parent pom | Trung bình | Nâng Boot 3.2 → 3.5 có thể lộ lỗi Hibernate |
| S1.2b starter + auto-config | **Cao** | Mất `application-common.properties` là lỗi im lặng (TRAPS C5) — bắt buộc có test property |
| S1.2c tách contract | Thấp (nhưng dài) | Cơ học, ~330 import; hợp với model nhỏ |
| S1.3a–S1.3d gộp service | **Cao** | Va chạm bean/table/mapping (TRAPS C1–C4); S1.3c (booking, 4 module) là nặng nhất |
| S1.5 chốt event contract | Trung bình | Store rỗng nên sai thì xoá chạy lại; nhưng đây là cửa sổ duy nhất còn mở — bỏ qua là tự chuốc upcaster cho bước 2 |
| S1.7 Docker | Trung bình | Bẫy context + JAVA_OPTS + healthcheck |
| S2.2 port + sửa `deleteAppointment` | **Cao** | Thay đổi hành vi duy nhất ở bước 2 |
| S2.5.1 ba rule ArchUnit | Thấp | Sub-step **duy nhất** được ghi store mới; ghi xong chạy lại lần hai và so sánh (B12) |
| S2.5.2a booking DTO + read side | **Cao** | Service nặng nhất (R1=30); dễ vượt ngưỡng 15 file — thà chia đôi theo vùng còn hơn vượt |
| S2.5.2b/c/d clinical, platform, identity/staff | Trung bình | Có mẫu `clinical/examination` để copy |
| S2.5.3 dời package | Trung bình | Cơ học nhưng nhiều file; `git diff --stat` phải gần như toàn `R`, và đếm file theo E9 |
| S2.5.4–5 `PatientDto`, `@Retryable` | Thấp | Mỗi cái sửa một bug cụ thể, bắt buộc kèm test chứng minh |
| S2.5.6 `QueueItemQueryHandler` | Trung bình | Có luật nghiệp vụ ẩn (`processingPriority = 9999`) — giữ nguyên hành vi |
| S2.5.7 account → CRUD | **Rất cao** | Xoá aggregate + event, đụng event catalog. **Không giao model nhỏ** |
| S3.1–3.2 policy | **Cao** | Idempotency + nhánh thất bại của saga |
| S3.3 notification event-driven | **Rất cao** | Sai = gửi lại email thật cho khách. Nên tự tay kiểm tra 3 lớp bảo vệ |

Với các dòng "Cao/Rất cao": vẫn để model nhỏ viết code, nhưng **bạn đọc kỹ diff** và chạy smoke test thật,
hoặc chạy `/code-review` trước khi đóng sub-step.

## 6. Nhịp độ đề xuất

| Tuần | Nội dung |
|---|---|
| 1 | S1.0 → S1.2d (parent pom + tách CommonService) |
| 2 | S1.3 (gộp service) + S1.4 (gateway) |
| 3 | S1.5 (event contract) + S1.6 (DB) + S1.7 (Docker) + S1.8 (smoke + tài liệu) → **merge bước 1** |
| 4 | S2.1 + S2.2 (ArchUnit + template booking) |
| 5 | S2.3 + S2.4 → **merge bước 2** |
| 5b | S2.5.1 + S2.5.2a–d (ranh giới DTO + read side, mỗi service một phiên) |
| 5c | S2.5.3 → S2.5.7 + smoke → **merge bước 2.5** |
| 6 | S3.1 → S3.2 |
| 7 | S3.3 → S3.5 + smoke → **merge bước 3** |

Sau mỗi bước lớn: cập nhật `CLAUDE.md` (TRAPS E3) rồi mới sang bước sau. Nếu bỏ qua việc này, phiên làm việc
tiếp theo sẽ đọc tài liệu cũ và undo dần công sức của bước trước.
