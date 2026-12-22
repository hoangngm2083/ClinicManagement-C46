# Refactor c46 BE — Tổng quan & quyết định đã chốt

> Tài liệu này là **nguồn sự thật** cho toàn bộ đợt refactor. Mọi phiên làm việc (kể cả model nhỏ)
> phải đọc file này + `TRAPS.md` trước khi sửa code. Không tự ý đổi các quyết định D1–D14.

## 1. Mục tiêu

Từ *distributed monolith* (12 module, 1 jar contract chung, 1 đơn vị build/deploy) sang
**4 service + 1 gateway**, mỗi service build/deploy/rollback độc lập.

Ba bước lớn (mỗi bước là một nhánh, **một commit duy nhất** khi merge):

| Bước | Nội dung | File |
|---|---|---|
| 1 | Bounded context + CommonService + Docker | `01-step1-boundaries-common-docker.md` |
| 2 | ArchUnit + template hexagonal chuẩn | `02-step2-archunit-hexagonal.md` |
| 2.5 | Layout adapter, read side phân tầng, phân quyền | `05-step2.5-layout-read-side-authorization.md` |
| 3 | Bỏ cross-BC command | `03-step3-cross-bc-commands.md` |

Thiết kế biên dữ liệu và đường truyền (sửa D12, thay mục 3.6 của bước 3, thêm việc làm được ngay ngoài ba bước):
`04-cqrs-transport-and-sourcing.md`.

**Bước 2.5 (`05-…`) thay layout đích của bước 2** và bỏ cặp annotation bảo đảm độ tươi ở `04-…#3-S2` + R17.
Nó chốt thêm: read side phân tầng (D2), phân quyền đặt trên application service với vị từ là cột trên read
model (D3, D4), role chỉ đến từ staff record (D6), và identity chỉ event-source cái context khác tiêu thụ (D7).

## 2. Context map đích

| Service mới | Module | Java package | Port | DB | Gộp từ |
|---|---|---|---|---|---|
| identity-service | `identity-service/` | `com.clinic.c46.identity` | 8081 | `identity_db` | AuthService + StaffService + Department |
| booking-service | `booking-service/` | `com.clinic.c46.booking` | 8086 | `booking_db` | PatientService + BookingService + MedicalPackageService + PaymentService |
| clinical-service | `clinical-service/` | `com.clinic.c46.clinical` | 9093 | `clinical_db` | ExaminationService + ExaminationFlowService |
| platform-service | `platform-service/` | `com.clinic.c46.platform` | 8084 | `platform_db` | NotificationService + FileService |
| api-gateway | `api-gateway/` | `com.clinic.c46.gateway` | 8080 | – | ApiGateway |

Thư viện (không phải service, không có `main`):

| Module | Package | Nội dung |
|---|---|---|
| `platform-starter/` | `com.clinic.c46.platform.starter` | Kỹ thuật thuần: Axon serializer/DLQ/deadline config, `BaseGlobalExceptionHandler`, `ErrorResponse`, paging helper, specification builder, `JwtTokenVerifier`, `BaseView`. **Auto-configuration**, không `@ComponentScan` toàn cục. |
| `identity-contract/` | `com.clinic.c46.identity.contract` | Event + query + query-DTO mà Identity **công bố** |
| `booking-contract/` | `com.clinic.c46.booking.contract` | Event + query + query-DTO mà Booking **công bố** |
| `clinical-contract/` | `com.clinic.c46.clinical.contract` | Event + query + query-DTO mà Clinical **công bố** |
| `platform-contract/` | `com.clinic.c46.platform.contract` | Event + query + query-DTO mà Platform **công bố** |

### Luật phụ thuộc (ArchUnit sẽ ép ở bước 2)

```
<x>-service  ->  <x>-contract            (contract của chính nó)
<x>-service  ->  <y>-contract            (chỉ contract của context khác)
<x>-service  -/->  <y>-service           (CẤM tuyệt đối)
<x>-contract -/->  bất kỳ service nào     (CẤM)
<x>-contract -> jackson-annotations, axon-messaging (chỉ vậy; KHÔNG spring, KHÔNG jpa)
platform-starter -> không phụ thuộc contract nào
```

## 3. Quyết định đã chốt

**D1 — Event store rỗng: không có dữ liệu cũ, không cần upcaster.**
Toàn bộ dữ liệu (Axon Server + Postgres) đã bị xoá trước khi bắt đầu refactor, mọi môi trường. Không còn
event nào mang FQN cũ ⇒ đổi package **không** phá gì, và các phương án upcaster / reset / snapshot đều
không còn chỗ dùng ở bước 1.

> **Đã xác nhận 2026-09-21**: máy dev không còn volume `axon-events`/`axon-data`/`pgdata`, và EC2 cũng đã
> xoá. Không còn môi trường nào giữ event cũ. Điều duy nhất có thể lật ngược D1 là ai đó restore một backup
> cũ vào Axon Server — nếu chuyện đó xảy ra thì `migrate_axon_event.md` và phương án upcaster quay lại đầy đủ.

Nhưng đây là **lúc duy nhất việc gỡ event khỏi FQN Java là miễn phí**, nên vẫn làm ngay ở `01-…#S1.5`
(rút gọn, xem `migrate_axon_event.md` mục 2–4 — mục 1, 5, 6, 8 về audit/legacy/upcaster không còn áp dụng):

1. **Chốt event type ổn định** (`medical-package-created-v1`…) thay vì để `payloadType` = FQN. Làm ngay bây giờ
   thì lần đổi package sau không phải viết upcaster; làm sau thì phải.
2. **Bỏ `JacksonSerializer.defaultTyping()`** để payload không nhúng `@class`. Rà soát cho thấy không event nào
   có collection đa hình — chỉ có `Set<String>` và `JsonNode` (Jackson xử lý được cả hai). Vẫn phải verify bằng
   smoke test thật, nhưng store rỗng nên sai thì chỉ việc xoá và chạy lại.
3. **`@AggregateRoot(type = "…")`** ghim `aggregateType` — không bắt buộc lúc này vì store rỗng, nhưng thêm vào
   là miễn phí và chặn đúng cái bẫy đã suýt xảy ra.

Áp dụng từ **bước 2 trở đi thì hết miễn phí**: lúc đó hệ thống đã chạy và có event thật, nên các bẫy
TRAPS **B3/B4** (đổi package = đổi processing group = replay) vẫn còn nguyên hiệu lực.

**D2 — Không đổi hợp đồng ra ngoài.** Đường dẫn REST public (`/api/auth/**`, `/api/patient/**`,
`/api/staff/**`, `/api/booking/**`, `/api/slot/**`, `/api/appointments/**`, `/api/medical-package/**`,
`/api/medical-service/**`, `/api/medical-form/**`, `/api/examination/**`, `/api/payment/**`,
`/api/files/**`, `/api/notification/**`, `/ws/exam-workflow/**`, `/api/ai/**`), field của
request/response DTO, mã lỗi và envelope `ErrorResponse` **giữ nguyên**. FE không phải sửa gì.

**D3 — Department ở Identity.** Identity = Auth + Staff + Department (tổ chức). Clinical và Booking
lắng nghe event để rebuild DepartmentView. Lý do: Department là dữ liệu organizational (Staff ⊆ Department).

**D4 — Patient ở Booking.** Booking = Patient + Medical-Package + Booking + Payment (thương mại).
Patient là aggregate owner, vì booking là customer order. Clinical lắng nghe event để rebuild PatientView.

**D5 — DB service gộp: tạo DB mới rỗng, seed lại từ đầu.**
Không copy bảng, không copy `token_entry`/`saga_entry` — chúng cũng đã rỗng (D1). Không có read model nào để
replay ở bước 1; dữ liệu demo dựng lại bằng `/migrate/**` + `infrastructure/demo-import/`.

**D6 — Axon Server giữ 1 context `default`.** Tách context theo BC là việc sau, **ngoài phạm vi** 3 bước này.

**D7 — Một parent pom duy nhất** (`c46-parent`) pin Java 21, Spring Boot 3.5.7, Axon 4.11.2, Lombok.
Mọi module đặt `<parent>` là `c46-parent`. Hết version drift.

**D8 — Cross-BC command tồn tại tạm ở bước 1**, đặt trong contract của context **sở hữu aggregate đích**
(ví dụ `CreateInvoiceCommand` → `booking-contract`), kèm `// TODO(step3): replace with policy on event`.
Bước 3 xoá hẳn.

**D9 — Platform service = 2 module nghiệp vụ trong 1 process**: package `com.clinic.c46.platform.notification`
và `com.clinic.c46.platform.file`. Không trộn lẫn class của hai bên.

**D10 — Không thêm dependency mới** ngoài: `archunit-junit5` (bước 2) và plugin Docker/buildx. Không Kafka,
không Testcontainers, không MapStruct — trừ khi người dùng yêu cầu.

**D11 — Giữ toàn bộ test hiện có.** 33 file test, trong đó có saga/aggregate/projector test thật.
Test đổi package thì `git mv` + sửa import, **không xoá, không rewrite**.

**D12 — Chính sách dữ liệu giữa các context (chốt 2026-09-21, ~~`03-…#3.6`~~ sửa lại 2026-09-21 ở
`04-cqrs-transport-and-sourcing.md`; FINDINGS F70, F74, F76).**
Xuyên context chỉ có event một chiều; không có command xuyên context. Dữ liệu của context khác dùng cho danh sách,
join, projection hoặc kiểm tra tồn tại thường xuyên ⇒ replica nuôi bằng event; câu hỏi hiếm và cần mới nhất ⇒ query
sang context sở hữu. Mỗi loại dữ liệu một cơ chế, projector không hỏi ra ngoài. Trong một service không có replica
dữ liệu của chính mình. `CommandGateway`/`QueryGateway`/`EventGateway` dùng thẳng ở `application` và
`infrastructure`, chỉ cấm ở `domain` (R9); không tạo `CqrsGateway` chung.

> Phần bị **bỏ** khi sửa: "trong một service không đi vòng bus giữa các vùng" — đó là quy tắc đường truyền, xử lý
> bằng cấu hình bus (D13), không phải bằng việc viết lại 81 điểm gọi.

**D13 — Đường truyền tách khỏi kiến trúc (chốt 2026-09-21, `04-…#2`).** Axon Server giữ vai trò event store và phát
event xuyên context; hai vai trò còn lại quyết riêng: query nội bộ không ra khỏi JVM (`axon.axonserver.shortcut-queries-to-local-handlers=true`),
và command bus chuyển sang cục bộ (`AsynchronousCommandBus`) ở từng service **sau khi** service đó không còn nhận
command từ service khác. Chi phí đường truyền không bao giờ là lý do để sửa chỗ gọi.

**D14 — Port mang bảo đảm, adapter chọn cơ chế (chốt 2026-09-21, `04-…#3`).** Mọi câu hỏi sang context khác nằm sau
một port ở `application/port/out`, tên là câu hỏi nghiệp vụ, kiểu dữ liệu của chính bên hỏi, và gắn đúng một trong
`@StaleTolerant` / `@RequiresFreshData`. Adapter ở `infrastructure/adapter/out` là nơi duy nhất biết câu trả lời đến
từ replica hay từ query, và ôm luôn timeout, map lỗi, chờ replica trễ. Độ tươi là một phần của câu hỏi; cách lấy
thì không.

## 4. Bất biến (mọi sub-step phải thoả)

1. `mvn ... verify` xanh (trừ các test đỏ sẵn ghi ở mục 6) trước khi đóng sub-step.
2. **Một bước lớn = một commit.** Sub-step là mốc verify, không phải mốc commit: trong lúc làm cứ tạo
   checkpoint `wip: <sub-step>` cục bộ để có đường lùi, rồi squash toàn bộ thành một commit trước khi merge
   (TRAPS E1). Không gộp hai sub-step vào một lượt làm.
3. Dùng `git mv` khi di chuyển file (giữ history, thấy rename trong diff).
4. Không sửa file trong `*/target/`, `*/bin/`, `ai-service/venv`, `ai-service/.venv`.
5. Không commit `.env`, `.env.prod`.
6. Không đụng `ai-service/` (trừ biến môi trường trong compose nếu tên service đổi).
7. Không "dọn dẹp tiện tay": không đổi tên biến, không format lại file, không dịch comment tiếng Việt cũ.

## 5. Lệnh build (bắt buộc, theo CLAUDE.md)

```bash
mvn -Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full <goal>
```

- Cài thư viện dùng chung trước (sau bước 1.2):
  `mvn ... -pl platform-starter,identity-contract,booking-contract,clinical-contract,platform-contract install`
- Build 1 service: `mvn ... -pl booking-service -am test`
- 1 test: `mvn ... -pl booking-service -Dtest=PatientAggregateTest test`

## 6. Baseline test (đỏ từ trước — KHÔNG phải do refactor)

- `NotificationService … FormIoHtmlRendererTest#testFileRendering` — đỏ sẵn.
- Mọi `*ApplicationTests#contextLoads` — cần Postgres + Axon Server theo hostname docker-compose, đỏ khi chạy ngoài Docker.

Chạy `mvn ... -Dmaven.test.failure.ignore=true test` **trước khi bắt đầu** và lưu output vào
`docs/refactor/baseline-tests.txt` để so sánh về sau. Thiếu `-Dmaven.test.failure.ignore=true` thì build dừng
ở module đỏ đầu tiên và các module sau bị SKIPPED — baseline khi đó không so sánh được (FINDINGS **F17**).

## 7. Definition of Done từng bước

**Bước 1:** 5 module Maven (4 service + gateway) + 5 thư viện (`platform-starter` + 4 contract); không còn
module `CommonService` và 11 module service cũ; event ghi ra dùng event type ổn định, không phải FQN (D1);
`docker compose -f infrastructure/docker/docker-compose.yml -f infrastructure/docker/docker-compose.dev.yml up` chạy đủ 4 service + gateway + infra; smoke test ở
`01-…#S1.8` pass; `CLAUDE.md` + `readme.md` đã cập nhật.

**Bước 2:** mỗi service có `ArchitectureTest` xanh; `domain/` không còn `@Entity`/`jakarta.persistence`;
có `application/port/in` + `application/port/out`; repository Spring Data là port của application (`application/port/out`) còn `@Entity` read model nằm ở `infrastructure/persistence/projection` (FINDINGS F78).

**Bước 3:** `grep -r "CommandGateway" <x>-service` không còn chỗ nào gửi command của context khác;
mỗi contract chỉ còn event + query mà context khác thật sự gửi; không còn replica của dữ liệu cùng service; projector
không phụ thuộc `QueryGateway`; mọi query xuyên context nằm sau port ở `adapter.out` (D12); luồng booking / khám /
thanh toán / email chạy đúng end-to-end.
