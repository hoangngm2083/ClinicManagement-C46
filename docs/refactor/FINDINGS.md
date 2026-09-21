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

## Ghi nhận ở S1.1

| # | Hiện trạng | Tác động | Đề xuất |
|---|---|---|---|
| F19 | Spring Cloud 2024.0.x chỉ chạy với Boot 3.4.x (`CompatibilityVerifier` chặn Boot 3.5.7) | gateway không lên được sau khi nâng parent | đã nâng lên 2025.0.0, đổi starter sang `spring-cloud-starter-gateway-server-webflux` và prefix property `spring.cloud.gateway.server.webflux.*` (3 file properties) |
| F20 | `management.endpoint.gateway.enabled` (gateway `application.properties`) bị Boot báo là key không còn được hỗ trợ (thay bằng `.access`) | actuator endpoint `gateway` có thể không bật như ý | sửa riêng, ngoài phạm vi S1.1 |
| F21 | Nhiều pom con đã pin version lệch parent (`spring-retry 2.0.3`, `spring-aspects 6.1.5`, `caffeine 3.2.2`, `websocket 3.5.7`, `data-redis 3.5.6`) | drift | đã bỏ pin, dùng version do Boot BOM quản lý |

## Ghi nhận ở S1.2

| # | Hiện trạng | Tác động | Đề xuất |
|---|---|---|---|
| F22 | `JwtTokenVerifier` là `@Component` bắt buộc `app.jwt.secret`, nhưng chỉ ExaminationFlow (và Auth/Gateway) khai báo key này; các service cũ có `CommonServiceConfig` component-scan nó | Booking/Exam/Package/Patient/Payment/Staff nhiều khả năng đã không khởi động được từ commit thêm JWT filter | `@ConditionalOnProperty("app.jwt.secret")` trên `JwtTokenVerifier`; starter đăng ký nó qua auto-config |
| F23 | `PageAndSortHelperImpl`, `SpecificationBuilderImpl` trước đây vào qua component-scan | nếu auto-config không import thì service mất bean | `PlatformAutoConfiguration` import tường minh cả hai (ngoài danh sách trong plan) |
| F24 | `PatientService` nạp `application-common.properties` bằng `spring.config.import` (ưu tiên cao hơn `application.properties`), các service khác dùng `@PropertySource` (ưu tiên thấp nhất) | `management.endpoints.web.exposure.include=health` của Patient nay thắng file common (trước đây bị đè thành `health,info,metrics,env`) | thống nhất `@PropertySource` ở `CommonAxonConfig`; Patient sẽ biến mất ở S1.3c |
| F25 | `GetAllPackagesQuery` (dùng `SortDirection`) chỉ được dùng trong MedicalPackageService (controller → handler) | đưa vào contract sẽ kéo `platform-starter` vào contract | chuyển thành query nội bộ của MedicalPackageService thay vì vào `booking-contract` |
| F26 | `MedicalPackagePrice` là `@Embeddable` JPA nhưng được dùng làm phần tử trong event | `booking-contract` phải có `jakarta.persistence-api` (scope provided), trái luật "contract không JPA" | bước 2: tách value object thuần cho event và `@Embeddable` riêng cho view |

### Bảng "service dùng contract nào" (cuối S1.2d — nền cho luật ArchUnit ở bước 2)

Mọi service đều dùng `platform-starter`. Cột còn lại là các contract mà code thật sự import (trước khi gộp service).

| Service (cũ) | identity | booking | clinical | platform |
|---|---|---|---|---|
| BookingService | ✓ | ✓ | | ✓ |
| AuthService | ✓ | | | ✓ |
| NotificationService | | ✓ | ✓ | ✓ |
| PatientService | | ✓ | | |
| MedicalPackageService | ✓ | ✓ | | ✓ |
| StaffService | ✓ | | ✓ | |
| ExaminationService | ✓ | ✓ | ✓ | ✓ |
| ExaminationFlowService | ✓ | ✓ | ✓ | |
| PaymentService | ✓ | ✓ | ✓ | ✓ |
| FileService | | | | ✓ |

Command tạm nằm trong contract (D8, bước 3 xoá): `CreateAccountCommand`, `VerifyEmailCommand` (identity); `CreatePatientCommand`, `DeletePatientCommand`, `CreateInvoiceCommand` (booking); `CreateExaminationCommand`, `CompleteExaminationCommand`, `AddResultCommand` (clinical); `UploadCsvFileCommand` + 5 command notification (platform). Các command "nội bộ" sẽ được chuyển vào service sở hữu ở S1.3a–c.

## Ghi nhận ở S1.3

| # | Hiện trạng | Tác động | Đề xuất |
|---|---|---|---|
| F27 | Máy thực thi không pull được image Docker Hub (`failed to copy: httpReadSeeker ... cloudfront`) | Không boot được service thật, không có Axon dashboard/DLQ/docker build/smoke test ở S1.3, S1.5, S1.7, S1.8 | thay bằng kiểm tra tĩnh (trùng tên class/`@Table`/`@RequestMapping`) + `mvn test`; **toàn bộ phần verify runtime phải chạy lại trên máy có Docker** |
| F28 | Hai `*ApplicationTests#contextLoads` của Examination/ExaminationFlow trùng nhau | D11 cấm xoá test | giữ bản ExaminationFlow đổi tên thành `ClinicalServiceApplicationTests`; bản Examination (test rỗng giống hệt, đỏ sẵn) bỏ cùng module |
| F29 | S1.3b — `MigrateController` (Auth, `/migrate/database`) và `MigrationController` (Staff, `/migrate/mock-data`) cùng prefix `/migrate` nhưng **khác sub-path** | không có `Ambiguous mapping` thật; giả định của TRAPS C3 không đúng cho identity | giữ nguyên hai controller và đường dẫn, không gộp thành `IdentityMigrationController` |
| F30 | S1.3b — `GlobalExceptionHandler` của Auth không kế thừa `BaseGlobalExceptionHandler` và có catch-all `Exception` → 500 | sau khi gộp, Staff (vốn dùng Base: `RuntimeException` → 400/404) sẽ bị catch-all này nuốt | Auth handler nay `extends BaseGlobalExceptionHandler`, `@Order(HIGHEST_PRECEDENCE)`, bỏ catch-all. Hệ quả: `RuntimeException` ở Auth trả 400 kèm message (trước là 500); `MethodArgumentNotValidException` ở Staff trả 400 (trước là 500) |
| F31 | S1.3b — Auth có Spring Security `anyRequest().authenticated()`, Staff trước đây không có | endpoint `/staff/**`, `/department/**`, `/migrate/**` sẽ 401 ở tầng service | thêm `permitAll` cho ba path này trong `SecurityConfig` (gateway vẫn là chốt chặn JWT); nên siết lại ở bước sau |
| F32 | S1.3c — `PatientService` đặt `axon.deadline.enabled=false`; Booking có saga dùng deadline | nếu giữ key này trong service gộp thì deadline của saga tắt | **không** đưa key vào `booking-service`; các key khác (logging DEBUG của Patient, `bulk.import.*`, `vnpay.*`) được gộp nguyên |
| F33 | S1.3c — `Shift` có hai bản: `identity.domain.Shift` và `booking.domain.Shift`; bản `platform-starter/type/Shift` đã xoá | enum trùng ở hai context, đổi một bên không kéo bên kia | chấp nhận (mỗi context sở hữu enum của mình); nếu hai bên cần cùng giá trị thì bàn ở bước 2 |
| F34 | S1.3c — MedicalPackage owner (`catalog.*`) và replica (`appointment.*.MedicalPackageRepView`, bảng `medical_package_rep`) nằm cùng process/DB; `ExistsMedicalPackageByIdQuery` cũng có hai bản (contract và Booking-local) | dữ liệu và query handler trùng chức năng | bước 2/3 quyết định bỏ replica (TRAPS C1b) |

## Ghi nhận ở S1.5

| # | Hiện trạng | Tác động | Đề xuất |
|---|---|---|---|
| F35 | `axon.serializer.events=jackson` / `messages=jackson` (application-common) khiến Axon autoconfig build `eventSerializer`/`messageSerializer` **riêng** từ `ObjectMapper`, không dùng bean `serializer` tuỳ biến. `defaultTyping()` trước đây chỉ tác động serializer chung (saga, deadline…), nên event nhiều khả năng đã không có `@class` từ đầu | serializer tuỳ biến (stable type) sẽ bị bỏ qua nếu không đổi key | đổi hai key thành `default` (dùng lại serializer chung); `AxonSerializerWiringTest` chốt hành vi này. **Chưa xác nhận ở runtime** (F27) — kiểm bằng dashboard `:8024` khi có Docker |
| F36 | Type ổn định khai báo tường minh ở `META-INF/c46/event-types.properties` của từng contract/service (`<kebab-case-tên-event>-v1`); `StableTypeJacksonSerializer` đọc mọi file như vậy trên classpath | không có lookup theo tên class; class không đăng ký vẫn lưu bằng FQN (deadline payload, v.v.) | `EventCatalogTest` ở mỗi service fail nếu có class `*Event` trong package `.event.` chưa được đăng ký; `EventTypeRegistry.load` fail-fast khi trỏ vào class không tồn tại hoặc trùng type |
| F37 | Command/query payload cùng đi qua serializer chung nhưng vẫn mang FQN (chỉ event được đăng ký) | đổi package command/query đổi tên message trên Axon Server (không lưu bền, chỉ ảnh hưởng deploy lệch phiên bản) | chấp nhận; bước 3 xoá dần cross-BC command |
| F38 | `@AggregateRoot(type = "<Tên class>")` đã đặt cho cả 15 aggregate; `AggregateTypeTest` (mỗi service) ghim danh sách | đổi tên/di chuyển aggregate không đổi `aggregateType` đã lưu | — |
| F39 | S1.6 — `init-db.sh` giờ tạo `identity_db`, `booking_db`, `clinical_db`, `platform_db`, `vector_db` và áp Quartz cho bốn DB đầu; `psql -l` / `\dt` **chưa kiểm được** (F27) | — | chạy lại bước Verify của S1.6 trên máy có Docker. `platform-service` chưa có `spring-boot-starter-quartz` nên schema QRTZ ở `platform_db` hiện chưa dùng tới |

## Ghi nhận ở S1.7

| # | Hiện trạng | Tác động | Đề xuất |
|---|---|---|---|
| F40 | S1.7 — **chưa chạy được** `docker compose up`, `docker build`, debugger, hot reload (F27). Đã kiểm: `docker compose config -q` xanh cho base / dev / prod; gateway jar boot thật (5 route, JWT 401, health UP) | Dockerfile, healthcheck, lệnh `mvn` trong dev compose, `!reset`, biến môi trường pass-through (`JWT_SECRET:`) mới chỉ được kiểm tĩnh | chạy lại phần Verify của S1.7 trên máy có Docker; cần Compose ≥ 2.24 |
| F41 | S1.7 — `docker-compose.deploy.yml` đã xoá dù plan bảo xoá sau khi prod chạy được trên EC2: file này trỏ `./AuthService`, `./PaymentService`… không còn tồn tại nên đã không dùng được | prod chỉ còn `docker-compose.prod.yml` (chưa thử trên EC2) | nếu prod lỗi, lấy lại file cũ từ git history làm tham chiếu |
| F42 | S1.7 — volume đổi tên trong prod (`postgres_data`→`pgdata`, `axon_data`→`axon-data`, `axon_events`→`axon-events`, `redis_data`→`redis-data`): base và prod dùng chung một bộ tên | EC2 đã xoá sạch dữ liệu (D1) nên không mất gì; nếu ai restore backup cũ thì phải gắn vào đúng tên volume mới | — |
| F43 | S1.7 — heap đã rà lại (D3, `JAVA_OPTS` giờ có hiệu lực): identity 768m/1g, booking 1g/1.5g, clinical 768m, platform 768m, gateway 512m/1g (dev/prod) | booking gộp 4 service nên heap 1.5g ở prod là ước lượng, chưa đo | đo trên EC2 và chỉnh |
| F44 | S1.7 — prod bắt buộc `JWT_SECRET` (`:?`) cho identity/clinical/gateway; trước đây rơi về secret mặc định nằm trong repo | thiếu biến thì compose từ chối khởi động | thêm `JWT_SECRET` vào `.env.prod`; nên đổi secret mặc định trong `application*.properties` |
| F45 | S1.7 — client Axon trong prod không gửi token dù Axon Server bật `ACCESS_TOKEN` (giữ nguyên hành vi cũ của deploy compose) | nếu Axon Server thật sự bắt token thì service không nối được | xác nhận trên EC2; nếu cần thêm `AXON_AXONSERVER_TOKEN` |

## Ghi nhận ở S1.8

| # | Hiện trạng | Tác động | Đề xuất |
|---|---|---|---|
| F46 | S1.8 — **smoke test 1–10 chưa chạy** (F27). Đã cập nhật `CLAUDE.md`, `readme.md`, `deploy-ssl-guide.md`; `nginx.conf` trỏ `identity-service`/`clinical-service`; `setup-ssl.sh` vẫn dùng container `nginx-prod` nên prod compose giữ `container_name: nginx-prod` riêng cho nginx | bước 1 chưa đủ điều kiện Definition of Done (`docker compose up` + smoke) | chạy smoke test trên máy có Docker trước khi squash và merge; các `wip:` chưa được squash (việc của người mở PR — PROMPTS.md) |
| F47 | Bước 2 và 3 chưa làm: điều kiện tiên quyết của chúng (bước 1 đã merge, compose dev chạy được, kiểm `token_entry`/processing group thật, smoke test, thử "xoá `platform_db` → 0 email gửi lại") đều cần hạ tầng chạy thật | — | làm sau khi bước 1 được xác nhận chạy được và merge |

## Kiểm tra runtime (docker compose, 2026-09-21)

| # | Kết quả | Ghi chú |
|---|---|---|
| F48 | **Đã kiểm với Docker thật** (base compose, cổng không mở ra host): 7 container `healthy` + gateway + ai-service; 4 DB có `QRTZ_*` (11 bảng) và `token_entry`; `dead_letter_entry` = 0 ở cả 4 DB | thay cho phần chưa kiểm ở F27/F40 cho: khởi động không lỗi bean/entity/mapping, Quartz, healthcheck |
| F49 | Login qua gateway 200; `GET` staff, department, medical-package, medical-service, examination, patient, appointments = 200 với JWT, 401 không JWT | route và JWT đúng. `payment/invoices`, `notification`, `files` không có GET list (lỗi `No static resource`, hành vi sẵn có) |
| F50 | Tạo department qua gateway → 201, đọc lại từ read model OK; event trong Axon Server: `payloadType=department-created-v1`, không `@class`, `aggregateType=DepartmentAggregate` | S1.5 đã chứng minh ở runtime |
| F51 | `MailHealthIndicator` đăng nhập SMTP mỗi lần `/actuator/health`; Gmail từ chối (534-5.7.9) làm platform-service `unhealthy` và chặn gateway khởi động | tắt `management.health.mail.enabled=false` trong platform-service; credential mail (app password) vẫn phải đúng để gửi mail |
| F52 | Chưa kiểm: luồng đặt lịch (saga + OTP mail), VNPay IPN, WebSocket, upload CSV, dev override (debug/hot reload), build image prod, kích thước image | cần dữ liệu/credential thật |

## Kiểm tra E2E saga đặt lịch (2026-09-21) — phát hiện hồi quy do S1.5

| # | Hiện trạng | Tác động | Xử lý |
|---|---|---|---|
| F53 | 🔴 S1.5 bỏ `defaultTyping()` cho **mọi** serializer. Plan chỉ xét *event*, không xét *query response*: handler trả `Optional<T>`/`List<T>` mất kiểu phần tử qua JSON và người gọi nhận `LinkedHashMap` (`ClassCastException`). Lộ ra ở `SendAppointmentInfoCommand` → `GetAppointmentDetailsByIdQuery` (mail xác nhận lịch hẹn không gửi được); nguy cơ tương tự ở mọi `Optional`/`List` liên service | saga vẫn `APPROVED` nhưng khách không nhận mail xác nhận; unit test không bắt được | `CommonAxonConfig`: serializer chung + message **giữ `defaultTyping`** như trước; **event** có bean `eventSerializer` riêng (stable type, không `@class`). `CommonAxonConfigSerializersTest` chốt cả hai hành vi. E2E chạy lại: nhận đủ mail xác thực + xác nhận lịch hẹn, DLQ = 0, event vẫn `appointment-created-v1` không `@class` |
| F54 | Đổi typing của serializer chung làm `token_entry` cũ (định danh token store, ghi bằng build S1.5 không typing) không đọc được → service crash-loop `expected START_ARRAY ... Map` | chỉ xảy ra trên DB đã chạy build S1.5 cũ; DB mới không bị | đã xoá 19 dòng `token_entry` (identity/booking/clinical; không có saga đang chạy). Nếu môi trường khác gặp lỗi này: `DELETE FROM token_entry` (và `saga_entry` nếu không có saga in-flight) |
| F55 | Kịch bản E2E + SMTP giả (mailpit) lưu ở `docs/refactor/smoke/` | — | chạy: `docker compose -f infrastructure/docker/docker-compose.yml -f docs/refactor/smoke/docker-compose.smoke.yml up -d` rồi `bash docs/refactor/smoke/e2e-booking.sh` |

## Kiểm tra bổ sung (2026-09-21)

| # | Hạng mục | Kết quả |
|---|---|---|
| F56 | Saga đặt lịch E2E (SMTP giả mailpit) | ✅ sau F53: mail xác thực → OTP → patient → appointment `APPROVED` → mail xác nhận lịch hẹn; DLQ = 0. Unit: `BookingProcessingSagaTest` (13 test) |
| F57 | VNPay | Logic: `VNPayPaymentGatewayTest` (8 test: URL, số tiền ×100, IPv6→127.0.0.1, hết hạn, chữ ký HMAC-SHA512 tính độc lập, IPN hợp lệ / sai chữ ký / bị sửa số tiền). Live: URL do chính `VNPayPaymentGateway` sinh ra, mở trong browser pane → **"Website này chưa được phê duyệt"** kể cả khi đổi hash ⇒ `TmnCode V7Y4V0R8` (key sandbox cũ trong git history) **không còn hiệu lực**. `.env` không có `VNP_*` nên hiện thanh toán chưa có key |
| F58 | WebSocket (`html/index.html`) | ✅ kết nối thẳng `clinical-service:9093` (giống nginx) với JWT trong STOMP CONNECT; query queue-size qua Axon trả 0; lệnh take-next / in-progress trả đúng lỗi nghiệp vụ. ⚠ qua **gateway** không có token thì `/ws/exam-workflow/info` → 401 (trình duyệt không gắn được header vào WS handshake); prod dùng nginx bypass gateway nên route `/ws/exam-workflow` trong gateway thực tế không dùng được cho trình duyệt |
| F59 | Upload CSV | Bulk import ✅ (1/1 dòng, package được tạo, tải CSV từ URL cục bộ). Upload lên S3 ❌ `The AWS Access Key Id you provided does not exist` ⇒ `AWS_ACCESS_KEY` trong `.env` sai/hết hạn (request đã tới S3 qua gateway → platform-service) |
| F60 | Dev override | ✅ `docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --no-deps identity-service`: `mvn install` trong container + `spring-boot:run` ~2 phút lần đầu (cache `m2-cache`), health 200, cổng debug 5005 mở, sửa class + `mvn -o compile` trong container ⇒ DevTools restart sau ~4 giây |
| F61 | Image prod | Layer `RUN chown -R` nhân đôi jar → đổi `COPY --chown`. Sau sửa: booking 456 MB, gateway 362 MB (trước 626 / 438). Cố định ≈ 212 MB (Alpine 9 + fontconfig/ttf 38 + JRE 165) + fat jar 40–98 MB. Mục tiêu "<250 MB" không đạt được với `jre-alpine`; muốn đạt cần `jlink` JRE tối giản (bỏ `ttf-dejavu`/fontconfig nếu không render font) |
| F62 | Gom root vào `infrastructure/` trước bước 2: compose → `docker/`, `db/`, `nginx/`, `html/`, `demo-import/`, `.env*` → `env/`, `ec2.push.sh` + `setup-ssl.sh` + guide → `deploy/`; `AIService_Mechanism.md` → `AIService/docs/`. Kiểm bằng `docker compose config` base / dev / prod trước và sau: chỉ khác đường dẫn nguồn của mount và build context | Chưa chạy `up` trên layout mới. Project name ghim `name: be` (không thì thành `docker`, volume `be_*` đang có bị bỏ lại); phải truyền `--env-file infrastructure/env/.env` (compose chỉ tự nạp `.env` cạnh file compose). Stack đang chạy vẫn bind mount đường dẫn cũ ⇒ `up -d` để recreate. `logs/` chưa chuyển được vì container `ai-service` đang khoá ⇒ `down` (không `-v`), `mv logs infrastructure/logs`, `up`. `deploy.sh` trên EC2 nằm ngoài repo, cần trỏ lại đường dẫn mới và giữ project name cũ của server |
