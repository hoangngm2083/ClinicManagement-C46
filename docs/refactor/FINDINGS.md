# FINDINGS — phát hiện trong lúc refactor, KHÔNG sửa ngay

Quy tắc: thấy vấn đề ngoài phạm vi sub-step đang làm → ghi vào đây, không sửa (TRAPS **E2**).
Mỗi dòng: hiện trạng → tác động → đề xuất.

## Ghi nhận từ phiên khảo sát ban đầu (2026-09-20)

| # | Hiện trạng | Tác động | Đề xuất |
|---|---|---|---|
| F1 | `CommonService/converter/PriceMapConverter` không nơi nào dùng | rác | xoá ở S1.2b |
| F2 | `CommonService/exception/MissingServiceByIdException` không nơi nào dùng | rác | kiểm tra rồi xoá ở S1.2b |
| F3 | DTO/query trùng tên tồn tại song song ở CommonService và service: `AppointmentDetailsDto`, `MedicalPackageRepDto`, `ExistsMedicalPackageByIdQuery` | contract đang trôi (drift) | hợp nhất ở S1.2c, giữ đúng một bản trong contract |
| F4 | Gateway: chỉ số route `routes[10]` nằm chen giữa `[6]` và `[7]` | khó đọc, dễ ghi đè nhầm | đánh số lại ở S1.4 |
| F5 | Gateway route `/api/notification/**` + `StripPrefix=1` → `/notification/**`, nhưng controller là `/notifications` | endpoint notification qua gateway có thể đang 404 | xác nhận bằng curl; nếu hỏng thật thì đây là bug có sẵn, sửa riêng (không nằm trong D2) |
| F6 | `axon.eventhandling.processors.default.mode/batchSize` trong `application-common.properties` | Axon mặc định lấy **tên package** làm processing group, nên nhiều khả năng không có processor nào tên `default` ⇒ hai property này là no-op | xác nhận bằng `SELECT processor_name FROM token_entry;` rồi đặt `@ProcessingGroup` tường minh ở S2.2 |
| F7 | `JAVA_OPTS` trong compose không có hiệu lực (ENTRYPOINT exec form) | giới hạn heap chưa từng áp dụng | sửa ở S1.7, rà lại giá trị heap |
| F8 | `spring.jpa.hibernate.ddl-auto=update` ở tất cả service, Flyway chỉ có ở một vài chỗ | không review/rollback được schema | ngoài phạm vi 3 bước; cân nhắc Flyway toàn bộ sau bước 3 |
| F9 | `*/bin/` (~300MB) là bản sao source cũ do Eclipse sinh | grep/sed dễ sửa nhầm | xoá ở S1.0 + `.gitignore` |
| F10 | 7 controller `/migrate`, `/migration` seed dữ liệu, không có auth | ai cũng gọi được nếu lọt ra ngoài gateway | gộp lại khi merge service; cân nhắc chặn bằng profile `dev` |
| F11 | `spring.application.name=medical_package-service`, `FileService` (viết hoa) | tên pool/client-id lệch chuẩn | đổi khi gộp module ở S1.3c / S1.3d |
| F12 | Sau khi gộp booking: replica `MedicalPackageView`(`medical_package_rep`) + `ServiceRepView`(`service_rep`) của Booking và embeddable `MedicalPackageRep` của Payment nằm **cùng DB** với bản owner `medical_package`/`medical_service` | dữ liệu trùng, projector chạy thừa, tốn một vòng Axon cho thứ nằm ngay cùng process | S1.3c chỉ đổi tên để hết va chạm (TRAPS C1b); bỏ replica là quyết định của bước 2/3 |
| F13 | `ApiGateway/Dockerfile` dùng `eclipse-temurin:17-jre-alpine` trong khi mọi service khác dùng 21 | lệch runtime so với parent pom (Java 21) | đưa về 21 ở S1.7 |
| F14 | Test quan trọng của bước 3 (notification S3.3) cần Postgres + Axon Server sống; D10 cấm Testcontainers; `*ApplicationTests#contextLoads` vốn đã đỏ ngoài Docker | thao tác thủ công chạy một lần, không chặn được hồi quy về sau | giữ test round-trip serializer (S1.5) trong `mvn test`; cân nhắc Testcontainers sau bước 3 — cần xin phép vì trái D10 |
| F15 | DLQ (`JpaSequencedDeadLetterQueue`) có ghi nhưng repo **không có** endpoint/CLI nào xem hay replay `dead_letter_entry` | event lỗi rơi vào bảng rồi nằm im: không exception nổi lên, chỉ thiếu dữ liệu ở read model | S1.5 thêm query đếm DLQ vào Verify; công cụ xem/replay DLQ là việc sau bước 3 |
| F16 | Chưa có metrics/tracing (chỉ có actuator `health,info`, không khai báo micrometer, không OTLP) | khó chẩn đoán khi 4 service chạy cùng lúc | ngoài phạm vi (D10 cấm thêm dependency); cân nhắc sau bước 3 |

## Ghi thêm trong quá trình thực thi

<!-- mỗi phiên làm việc thêm dòng vào đây -->

## Ghi nhận ở S1.0

| # | Hiện trạng | Tác động | Đề xuất |
|---|---|---|---|
| F17 | Lệnh baseline trong `01-…#S1.0` (`mvn … test`) dừng ở `CommonServiceApplicationTests` đỏ sẵn nên 11 module còn lại bị SKIPPED | `baseline-tests.txt` không so sánh được | baseline đã chạy lại với `-Dmaven.test.failure.ignore=true`; dùng cùng cờ này khi so sánh ở các sub-step sau |
| F18 | Toàn bộ dữ liệu đã bị xoá — máy dev không còn volume `axon-events`/`axon-data`/`pgdata`, **EC2 cũng đã xoá** (xác nhận 2026-09-21) | **đã giải quyết** — D1 viết lại theo hướng store rỗng: bỏ upcaster, bỏ backup/fixture, S1.5 rút gọn còn chốt event contract | `docs/refactor/event-type-map.tsv` tạo ở S1.0 nay thừa, xoá khi tiện |
