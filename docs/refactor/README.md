# docs/refactor

Kế hoạch refactor backend c46: 12 module → **4 service + gateway** (identity, booking, clinical, platform + api-gateway),
CommonService → `platform-starter` + 4 contract theo context, Docker dev/prod tách bạch, hexagonal có ArchUnit canh,
bỏ cross-BC command. Dữ liệu đã xoá sạch nên không có migration event store — chỉ chốt event type ổn định
ngay từ đầu (D1).

| File | Dùng khi nào |
|---|---|
| [00-overview.md](00-overview.md) | **Đọc đầu tiên.** Context map đích, 10 quyết định đã chốt, bất biến, lệnh build, Definition of Done |
| [TRAPS.md](TRAPS.md) | **Đọc trước mỗi sub-step.** Bẫy Axon / Spring / Docker / build và bẫy hành vi model |
| [migrate_axon_event.md](migrate_axon_event.md) | Quy trình gỡ event store khỏi FQN Java. Store đang rỗng nên chỉ mục 2–4 (stable event type) được dùng ở `01-…#S1.5`; mục 1, 5, 6, 8 (audit/upcaster/deploy nhiều pha) để dành nếu sau này phải migrate thật |
| [01-step1-boundaries-common-docker.md](01-step1-boundaries-common-docker.md) | Bước 1: parent pom, tách CommonService, gộp service, gateway, DB, Docker |
| [02-step2-archunit-hexagonal.md](02-step2-archunit-hexagonal.md) | Bước 2: luật ArchUnit + layout hexagonal chuẩn |
| [03-step3-cross-bc-commands.md](03-step3-cross-bc-commands.md) | Bước 3: thay cross-BC command bằng event + policy / outbound port |
| [04-cqrs-transport-and-sourcing.md](04-cqrs-transport-and-sourcing.md) | Tách ba trục sở hữu / nguồn / đường truyền; thay D12. Mục 3-S2 và R17 đã bị `05-…#D5` thay tiếp |
| [05-step2.5-layout-read-side-authorization.md](05-step2.5-layout-read-side-authorization.md) | Bước 2.5: layout adapter theo công nghệ, read side phân tầng, phân quyền theo dòng, role một nguồn. **Thay layout đích ở `02-…`** |
| [PROMPTS.md](PROMPTS.md) | Cách chạy từng sub-step với model nhỏ: prompt mẫu, checklist review, xử lý khi build đỏ |
| [FINDINGS.md](FINDINGS.md) | Sổ ghi những thứ phát hiện nhưng **không** sửa trong sub-step hiện tại |

Nguyên tắc xuyên suốt: **một sub-step = một phiên làm việc**, **một bước lớn = một commit** (trong lúc làm
dùng checkpoint `wip:`, squash trước khi merge — TRAPS E1), build xanh mới đóng sub-step, không mở rộng
phạm vi, và `CLAUDE.md` phải được cập nhật ở sub-step cuối của mỗi bước.
