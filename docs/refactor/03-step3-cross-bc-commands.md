# Bước 3 — Bỏ cross-BC command

Nhánh: `refactor/step3-no-cross-bc-commands`
Điều kiện: bước 1 + 2 đã merge.
Đọc trước: `04-cqrs-transport-and-sourcing.md` (thay mục 3.6, thêm mục 3.0) và `TRAPS.md` mục **B1, B3, B4, B5**.

Đây là bước **đổi hành vi thật**. Mỗi thay đổi phải có test và phải chạy smoke test luồng tương ứng.

---

## 0. Sau khi gộp service, còn lại đúng 5 chỗ

Việc gộp ở bước 1 đã xoá sổ 5 chỗ — nay đều là command **nội bộ**:
`CreateAccountCommand` (Staff→Auth, cùng identity), `CreateExaminationCommand` + `CompleteExaminationCommand`
(ExamFlow→Examination, cùng clinical), và `CreatePatientCommand` + `DeletePatientCommand`
(`BookingProcessingSaga` và `PatientAggregate` nay cùng booking-service — D4). Còn lại:

| # | Từ → Đến | Command | Loại |
|---|---|---|---|
| 1 | booking → identity | `VerifyEmailCommand` | **A** – lệnh vào aggregate của BC khác |
| 2 | clinical → booking | `CreateInvoiceCommand` | **A** |
| 3 | booking → platform | `SendAppointmentInfoCommand`, `RemindAppointmentCommand` | **B** – gọi capability |
| 4 | clinical → platform, booking → platform, identity → platform | `SendExamResultEmailCommand`, `SendInvoiceEmailCommand`, `SendOTPVerificationCommand` | **B** |
| 5 | booking → platform | `UploadCsvFileCommand` | **B** |

**Loại A** là sai thật sự: một context ra lệnh cho aggregate của context khác ⇒ thay bằng **event + policy**.

**Loại B** không phải quan hệ giữa hai bounded context: Notification và File là *generic subdomain* (capability).
Cách đúng là **outbound port + adapter**, và chuyển sang **event-driven** khi thông báo là hệ quả của một
sự kiện nghiệp vụ. Giữ lại dạng gọi trực tiếp (port) cho hai trường hợp có lý do:
- payload là **bí mật** (mã OTP) — event được lưu vĩnh viễn trong event store, command thì **không**;
- cần **phản hồi đồng bộ** (upload file trả về URL).

---

## 3.0 — Query nội bộ không ra khỏi JVM (làm trước, không sửa code)

Làm **đầu tiên** của bước 3: không đụng một dòng code nào, và nó quyết định phạm vi thật của 3.6 — từ 81 điểm
gọi xuống còn 14 câu hỏi thật sự xuyên context. Cơ sở (đọc bytecode Axon 4.11.2): `04-…#T1`, FINDINGS **F76**.

**1. Audit trước — bắt buộc xanh:**

```bash
docs/refactor/smoke/audit-query-names.sh    # exit 1 = KHÔNG được bật
```

Ba mục phải rỗng: query name được handle ở hơn một service; `queryName` khai báo tay; `scatterGather` /
`subscriptionQuery`. Chạy lại **mỗi lần thêm query vào contract** — thêm một handler cho query name mà service
khác cũng handle là đổi hành vi ngầm (service hỏi sẽ tự trả lời).

**2. Bật shortcut** — một dòng trong `platform-starter/src/main/resources/application-common.properties`:

```properties
# Queries handled inside this JVM skip the Axon Server round trip; dispatch interceptors still run.
axon.axonserver.shortcut-queries-to-local-handlers=true
```

**3. Verify:** compose dev lên đủ 4 service + gateway; luồng booking đầy đủ (`01-…#S1.8` số 4) chạy đúng;
dashboard `:8024` tab Queries không còn đếm query nội bộ, event store vẫn nhận event; đo p95 của
`GET /api/slot`, `POST /api/slot`, `GET /api/appointments/{id}` trước và sau.

**Bẫy:** query nội bộ không còn đi qua Axon Server nên mất timeout/backpressure của server — handler chậm sẽ
giữ thread của người gọi lâu hơn, đo lại các endpoint nặng. Lật lại chỉ cần xoá property.

Checkpoint riêng (`wip: 3.0 local query shortcut`), squash vào commit của bước 3 như mọi mục khác (TRAPS **E1**).

---

## 3.1 — `VerifyEmailCommand`

**Trước:** `BookingProcessingSaga` → `commandGateway.send(VerifyEmailCommand)` → aggregate của Auth.

**Sau** — đây là mẫu chung cho mọi command **loại A**:
1. `booking-contract` thêm `EmailVerificationRequestedEvent(verificationId, email)`.
2. Saga đổi `commandGateway.send(...)` → `eventGateway.publish(...)`.
3. `identity-service` (vùng `auth`) thêm `application/policy/EmailVerificationPolicy`:
   `@EventHandler` → `commandGateway.send(new StartEmailVerificationCommand(...))` — command **nội bộ** của identity.
4. Kết quả trả về saga vẫn là `EmailVerifiedEvent` / `EmailVerificationFailedEvent` (đã có trong
   `identity-contract`) ⇒ saga **không đổi** phần lắng nghe, `associationProperty` giữ nguyên.

**Bẫy:**
- Id do saga sinh sẵn (giữ nguyên!) ⇒ policy phải idempotent: event deliver hai lần thì command thứ hai ném
  `AggregateIdentifierAlreadyExistsException` — **catch và bỏ qua**, nếu không event rơi vào DLQ và saga treo
  đến deadline.
- Nhánh thất bại **bắt buộc** tồn tại: command fail thì identity phải publish `*FailedEvent`, nếu không saga
  chỉ kết thúc bằng deadline 10 phút.
- `EmailVerificationProcessingSaga` của Auth đang có `@ProcessingGroup("email-verification-saga")` — đọc kỹ
  trước khi thêm policy để không tạo hai đường xử lý song song cho cùng một `verificationId`.

**Test:** `BookingProcessingSagaTest` (SagaTestFixture) sửa expect từ `expectDispatchedCommands` sang
`expectPublishedEvents`; thêm unit test cho policy (2 lần cùng event → 1 lần gọi command).

---

## 3.2 — `CreateInvoiceCommand`

**Trước:** `ClinicWorkFlowProcessingSaga` tự sinh `invoiceId`, tính `snapshotPrice`, gửi `CreateInvoiceCommand`,
rồi `associateWith("invoiceId")` và chờ `InvoiceCreatedEvent`.

**Sau (không cần phối hợp id):**
1. Saga **giữ nguyên phần tính giá** (dữ liệu dịch vụ/gói nằm ở clinical) và publish
   `MedicalFormBillingRequestedEvent(medicalFormId, patientId, snapshotPrice)` trong `clinical-contract`.
2. `booking-service` (vùng `billing`) có `MedicalFormBillingPolicy` `@EventHandler` → `IssueInvoiceCommand` nội bộ với
   `invoiceId` **tất định**: `UUID.nameUUIDFromBytes(("invoice:" + medicalFormId).getBytes())`.
3. Saga **bỏ** `SagaLifecycle.associateWith("invoiceId", …)` và đổi
   `@SagaEventHandler(associationProperty = "invoiceId")` → `"medicalFormId"`.
   Làm được vì `InvoiceCreatedEvent` **đã có sẵn** field `medicalFormId`, và saga vốn đã bắt đầu theo `medicalFormId`.

**Bẫy:**
- 🔴 Không dùng `UUID.randomUUID()` cho `invoiceId` trong policy: event deliver hai lần = hai hoá đơn cho một
  phiếu khám. Id tất định + aggregate đã tồn tại ⇒ catch `AggregateIdentifierAlreadyExistsException`, bỏ qua.
- Đổi `associationProperty` là thay đổi có rủi ro: chạy `SagaTestFixture` cho `ClinicWorkFlowProcessingSagaTest`
  trước và sau, và kiểm tra bằng tay một ca khám đầy đủ.
- Nếu sau này muốn vùng billing tự tính giá thay vì nhận `snapshotPrice`: nó dựng snapshot `MedicalPackageRep` bằng
  `GetAllPackagesInIdsQuery` (xem 3.6.e, F75), nhưng dữ liệu catalog có thể trễ ⇒ phải ném exception vào DLQ chứ **không** tạo hoá đơn sai giá.
  Ngoài phạm vi bước này.
- FE có thể gọi `GET /api/payment/invoices/{id}` ngay sau khi hoàn tất phiếu khám và nhận 404 trong vài trăm ms.
  Kiểm tra thực tế; nếu vỡ UX thì trả 202/`PENDING` thay vì đổi hợp đồng API.

---

## 3.3 — Notification chuyển sang event-driven

| Thông báo | Nguồn sự kiện (contract) | Dữ liệu còn thiếu lấy ở đâu |
|---|---|---|
| Thông tin lịch hẹn | `AppointmentCreatedEvent` (booking) | `GetAppointmentDetailsByIdQuery` (đã có) |
| Nhắc lịch hẹn | `AppointmentRemindedEvent` (booking) | như trên |
| Hoá đơn | `InvoiceCreatedEvent` (booking) | `GetInvoiceDetailsByIdQuery` (đã có) |
| Kết quả khám | `ExaminationCompletedEvent` (clinical) | `GetExamDetailsByIdQuery` (đã có) |
| **OTP** | **giữ command/port** — mã OTP không được nằm trong event store | – |

Platform bỏ `NotificationCommandHandler` cho 4 loại trên, thêm `…policy/*NotificationPolicy`.
Giữ `NotificationStrategyRegistry` + template hiện có (không đụng nội dung email).

### 🔴 Bẫy chết người: replay gửi lại email thật

Handler mới ⇒ processing group mới ⇒ token mới. Nếu initial token là tail, Axon sẽ phát lại **toàn bộ lịch sử
event** và Platform sẽ gửi lại mọi email đã từng gửi.

**Bắt buộc làm cả ba lớp bảo vệ:**

1. `@ProcessingGroup("platform-notification")` + cấu hình initial token = **head** cho group này
   (`TrackingEventProcessorConfiguration.andInitialTrackingToken(StreamableMessageSource::createHeadToken)`).
2. Bảng `sent_notification(event_id PRIMARY KEY, channel, sent_at)` — kiểm tra trước khi gửi, ghi sau khi gửi,
   trong cùng transaction với handler.
3. Chặn theo thời gian: bỏ qua (log WARN) mọi event có timestamp cũ hơn 24 giờ.

**Test bắt buộc trước khi merge:** với `MAIL_*` trỏ vào SMTP giả (MailHog hoặc `spring.mail.host=localhost`
port chết), xoá `platform_db`, khởi động lại platform-service, xác nhận **0** email được thử gửi cho dữ liệu cũ.

**Bẫy phụ:** `AppointmentRemindedEvent` được publish **trước** khi email gửi thành công (đánh dấu rồi mới gửi).
Nếu gửi fail, event đã nằm trong store → dựa vào DLQ + replay thủ công, không có cơ chế tự đánh dấu lại.
Ghi rõ hạn chế này vào `FINDINGS.md` hoặc đổi thứ tự nếu nghiệp vụ không chấp nhận.

---

## 3.4 — `UploadCsvFileCommand`

- `booking-service` (vùng `catalog`) định nghĩa `application/port/out/FileStoragePort` (`upload(bytes, name) → url`).
- `infrastructure/adapter/out/file/HttpFileStorageAdapter` gọi `POST /files` của platform-service
  (dùng `RestClient`, timeout rõ ràng, lỗi → exception nghiệp vụ của booking).
- Giữ `CsvFileUploadedEvent` nếu luồng bulk import vẫn cần chạy bất đồng bộ.
- Nếu thấy rủi ro cao hơn lợi ích (đang chạy ổn, có retry riêng): **được phép giữ nguyên command**, nhưng phải
  ghi lý do vào `FINDINGS.md`. Đây là capability call, không phải vi phạm ranh giới BC.

---

## 3.5 — Dọn contract & siết luật

1. Xoá mọi class `*Command` còn lại trong `*-contract` (trừ ngoại lệ đã ghi ở 3.4).
2. Thêm ArchUnit **R13**: `com.clinic.c46.*.contract..` không được chứa class có tên kết thúc `Command`.
3. Thêm ArchUnit **R14**: `..application.policy..` chỉ được gửi command của **chính context mình**
   (kiểm tra package của class command).
4. Cập nhật `CLAUDE.md`: thay câu "Services talk via Axon commands/events defined in CommonService" bằng
   "Giao tiếp giữa context: **event** (một chiều) + **query** (đọc); command chỉ tồn tại trong nội bộ một context;
   capability (mail/file) gọi qua outbound port", cùng chính sách dữ liệu ở 3.6 (P1–P4).

---

## 3.6 — Biên xuyên context: chính sách dữ liệu và query (D12)

> 🔴 **Mục này đã được thay bằng `04-cqrs-transport-and-sourcing.md` (2026-09-21).** Đọc file 04 trước.
> Thay đổi chính: P1 bỏ phần "không đi vòng bus giữa các vùng" (chuyển thành cấu hình bus ở **3.0**, D13), nên
> **bảng B gần như không còn việc**; P3 chặt hơn thành port mang `@StaleTolerant`/`@RequiresFreshData` (D14);
> thêm S4–S7. Bảng A, C, D, E và các bẫy bên dưới vẫn dùng được — chỉ đọc chúng qua lăng kính của file 04,
> và sau khi **3.0** đã chạy thì phạm vi còn lại là 14 câu hỏi xuyên context ở bảng T1 của file đó.

Quyết định (D12, FINDINGS F70, F74): để giữ đường lui nếu sau này đổi đường truyền giữa các context (ví dụ Kafka),
áp dụng bốn quy tắc. Số liệu bên dưới lập bằng grep ngày 2026-09-21 (khớp theo tên, có thể sót): **kiểm lại bằng
grep trước khi làm từng mục**.

| # | Quy tắc |
|---|---|
| P1 | **Trong một service không có replica và không đi vòng bus giữa các vùng.** Query từ vùng này sang vùng kia của cùng service gọi thẳng application service/repository của vùng đó. |
| P2 | **Xuyên context, dữ liệu dùng cho danh sách, join, projection hoặc kiểm tra tồn tại thường xuyên ⇒ replica nuôi bằng event.** Chấp nhận độ trễ của replica; đổi lại service chạy được khi context kia sập. |
| P3 | **Xuyên context, câu hỏi hiếm và cần dữ liệu mới nhất ⇒ query sau port nghiệp vụ** ở `application/port/out`, adapter ở `infrastructure/adapter/out/axon` bọc `QueryGateway` (có timeout, lỗi → exception nghiệp vụ). Tên port là câu hỏi nghiệp vụ (`StaffLookupPort.exists(id)`), không tạo `CqrsGateway` chung. |
| P4 | **Mỗi loại dữ liệu chọn đúng một cơ chế, và projector không bao giờ gọi query sang nơi khác.** Dữ liệu projector cần phải nằm trong event hoặc trong replica cùng processing group. |

**Phạm vi P1 (diễn giải, chốt ở F74):** chỉ áp dụng cho replica của dữ liệu cùng service và cho query *giữa các vùng*
(appointment↔catalog↔patient↔billing, examination↔workflow, staff↔auth). **Không** đổi controller → query handler
cùng vùng, service → handler cùng vùng và saga: đó là phía đọc CQRS chuẩn của Axon (F70), 81 điểm gọi, và gọi thẳng
sẽ bỏ interceptor/correlation của bus (TRAPS B8). Xét lại riêng nếu cần.

### Bảng A — replica của dữ liệu cùng service ⇒ gỡ (3.6.a)

| Replica (booking) | Bản gốc cùng service | Ghi chú |
|---|---|---|
| `MedicalPackageRepView` (`appointment/domain/view`, bảng `medical_package_rep`) + `MedicalPackageRepProjection` + `MedicalPackageRepQueryHandler` | `MedicalPackageView` (catalog) | có handler thừa cho `ExistsMedicalPackageByIdQuery` **khai báo hai lần** (contract và `appointment.domain.query`) |
| `ServiceRepView` (appointment) + `ServiceProjection` | `MedicalServiceView` (catalog) | |
| **Giữ** `MedicalPackageRep` (`@Embeddable` trong hoá đơn: id, name, price, priceVersion) | – | là **snapshot giá tại lúc lập hoá đơn**, không phải replica (F75). Chỉ đổi cách lấy dữ liệu, xem 3.6.e |
| **Giữ** `DepartmentViewRep` | – | dữ liệu của identity ⇒ đúng P2 |

Nơi đọc replica cần đổi (appointment): `AppointmentProjection`, `CreateSlotScheduler`, `SlotMigrationController`,
`MedicalPackageRepQueryHandler` — tìm chính xác bằng grep `MedicalPackageRepViewRepository|ServiceRepViewRepository`.

### Bảng B — query giữa các vùng của cùng service ⇒ gọi thẳng (3.6.b)

| Service | Điểm gọi | Query | Vùng đích |
|---|---|---|---|
| booking | `SlotServiceImpl:32` | `ExistsMedicalPackageByIdQuery` | catalog |
| booking | `BookingServiceImpl:39` | `ExistsPatientByIdQuery` | patient |
| booking | `InvoiceDetailsQueryHandler:50` | `GetPatientByIdQuery` | patient |
| booking | `AppointmentQueryHandler:147`, `AppointmentProjection:82` | `GetPatientOptByIdQuery` | patient |
| booking | `AppointmentMigrationController:104` (seeder) | `GetAllPatientsQuery` | patient |
| clinical | `QueueItemQueryHandler:152` | `GetExamDetailsByIdQuery` | examination |
| clinical | `QueueItemQueryHandler:229` | `GetServiceByIdQuery` — khai báo trong `booking-contract` nhưng do **chính clinical** trả lời từ `ServiceRepView` | đọc `ServiceRepViewRepository` trực tiếp, xoá query khỏi `booking-contract` |
| identity | `auth/.../MigrateController:42` (seeder) | `GetIdOfAllStaffQuery` | staff |
| booking | `InvoiceProjector:116` | `GetAllPackagesInIdsQuery` | catalog — xử lý ở 3.6.e |

### Bảng C — xuyên context ⇒ replica (3.6.c)

| Dữ liệu | Điểm gọi hiện tại | Replica | Ghi chú |
|---|---|---|---|
| Bệnh nhân (booking → clinical; D4 đã định clinical dựng lại view bệnh nhân từ event) | `MedicalFormServiceImpl:59` (`ExistsPatientById`), `ExaminationViewProjector:47` (`GetPatientById`) | **mới** `PatientRep(id, name, email)` ← `PatientCreatedEvent` (đã có đủ `patientId, name, phone, email`) | `PatientDeletedEvent` đang nội bộ booking; chỉ đưa vào `booking-contract` nếu muốn xoá replica. Clinical vốn đã lưu tên/email trong `ExamView` |
| Dịch vụ y tế (booking → clinical) | `ExaminationServiceImpl:70` (`ExistsServiceById`) | có sẵn `ServiceRepView` | chỉ đổi cách đọc |
| Khoa (identity → booking) | `MedicalServiceBulkStrategy:91` (`GetExistingDepartmentIds`), `MigrateController(catalog):42` (`GetIdOfAllDepartment`, seeder) | có sẵn `DepartmentViewRep` | chỉ đổi cách đọc |
| Bác sĩ / nhân viên (identity → clinical) | `ExaminationServiceImpl:47`, `QueueServiceImpl:105` (`ExistsStaffById`) | có sẵn `DoctorRepView` | **kiểm tra** `staffId` ở hai chỗ có luôn là bác sĩ không. Identity chỉ công bố `Doctor*Event`; `StaffCreatedEvent`/`StaffDeletedEvent` đang nội bộ. Nếu không đủ: đưa `Staff*Event` vào `identity-contract` và dùng `StaffRep`, hoặc chuyển sang P3 |

### Bảng D — xuyên context ⇒ query sau port (3.6.d)

| Câu hỏi | Điểm gọi | Port (ở bên hỏi) |
|---|---|---|
| Nhân viên có tồn tại khi tạo giao dịch (booking → identity) | `TransactionServiceImpl:87` | `StaffLookupPort` |
| Lịch hẹn của bệnh nhân theo ngày (clinical → booking) | `ClinicWorkFlowProcessingSaga:136` | `AppointmentLookupPort` (saga giữ field `transient`, B9) |
| Chi tiết hoá đơn (clinical → booking) | `QueueItemQueryHandler:200` | `InvoiceLookupPort` |
| Kích thước hàng đợi (identity → clinical) | `DepartmentServiceImpl:39` | `QueueLookupPort` |
| Chi tiết lịch hẹn, hoá đơn, kết quả khám (platform → booking, clinical) | `NotificationCommandHandler:75,115,157,204` — sẽ thành policy ở 3.3, làm cùng lúc | `AppointmentDetailsPort`, `InvoiceDetailsPort`, `ExamResultPort` |
| Seeder (booking → clinical, identity) | `InvoiceMigrationController:43,80` | **không port**: công cụ dev, chỉ bật ở profile `dev` (F10) |

### Bảng E — projector gọi query ⇒ bỏ (3.6.e, P4)

| Projector | Query | Hướng xử lý |
|---|---|---|
| `ExaminationViewProjector:47` (clinical) | `GetPatientById` → booking | `PatientRep` (3.6.c), **cùng processing group** với projector |
| `InvoiceProjector:108` (booking) | `GetMedicalFormById` → clinical | dữ liệu phiếu khám cần cho hoá đơn đưa vào event ở 3.2 |
| `InvoiceProjector:116` (booking) | `GetAllPackagesInIds` → catalog, để dựng snapshot `MedicalPackageRep` | snapshot (id, name, price, priceVersion) phải nằm **trong event**; hiện `InvoiceCreatedEvent` chỉ có `invoiceId, medicalFormId, snapshotPrice` |

### Tác vụ và thứ tự

| Mục | Việc | Làm cùng |
|---|---|---|
| 3.0 | Audit trùng query name + bật shortcut query nội bộ | **trước tất cả**, xem mục 3.0 |
| 3.6.a | Gỡ replica bảng A: projector, handler, entity, repository, query `ExistsMedicalPackageById` bản trùng; đọc thẳng bản gốc | – |
| 3.6.b | Bảng B: thay `queryGateway` bằng lời gọi application service/repository của vùng đích | sau 3.6.a |
| 3.6.c | Bảng C: `PatientRep` mới (projector + repository), đổi các điểm gọi sang đọc replica | – |
| 3.6.d | Bảng D: port + adapter `adapter/out/axon` (timeout, lỗi → exception nghiệp vụ) | **3.3** cho phần platform |
| 3.6.e | Bảng E: đưa dữ liệu cần thiết vào event | **3.2** cho `InvoiceProjector` |
| 3.6.f | Dọn contract + ArchUnit R15/R16 (dưới) | **3.5** |

Mỗi mục là một checkpoint riêng (TRAPS E1) và **đổi hành vi thật** (đường đọc), nên mỗi mục cần test riêng.

**Dọn contract (3.6.f):** chỉ giữ trong `*-contract` query mà context **khác** thật sự gửi. Xoá query chết
(`GetPackageByIdQuery`, `GetPackageDetailByIdQuery`, `ExistsDepartmentByIdQuery`: không có nơi gửi lẫn nơi xử lý
tìm thấy). Query chỉ còn dùng trong nội bộ một service (`ExistsAllServicesByIds`, `ExistsMedicalPackageById`,
`FindMedicalPackageById`, `GetAllPackagesInIds`, `GetAllPatients`, `GetPatientOptById`, `GetServiceById`,
`GetIdOfAllStaff`; và `ExistsPatientById`, `ExistsServiceById`, `GetPatientById`, `GetExistingDepartmentIds`,
`GetIdOfAllDepartment` sau khi 3.6.c xong) chuyển thành query nội bộ của service đó, như F25 đã làm cho
`GetAllPackagesQuery`.

**ArchUnit:**
- **R15** — class trong `..application..` không được dùng `<other>.contract.query..` trực tiếp; chỉ
  `..infrastructure.adapter.out..` được dùng. Thêm dạng `freeze`, gỡ dần theo 3.6.c–d.
- **R16** — class có method `@EventHandler` không được phụ thuộc `QueryGateway` (projector đọc dữ liệu cục bộ, hỏi
  nơi khác phải qua port). Thêm dạng `freeze`; `PaymentEventHandler:67` sẽ nằm trong store.

### Bẫy

- **Replica trễ là chủ đích (P2).** Kiểm tra tồn tại có thể trả `false` vài trăm ms sau khi tạo thực thể. Dùng chờ
  ngắn có giới hạn (`TransientDataNotReadyException` + `@Retryable`, B10) hoặc trả lỗi rõ ràng; không tạo dữ liệu sai.
- **Dựng lại phải tất định (P4).** Replica và projector dùng nó phải **cùng processing group**: Axon Server phát event
  theo thứ tự chỉ số toàn cục, nên `PatientCreatedEvent` luôn tới trước `ExaminationCreatedEvent`. Khác group thì rebuild
  có thể chạy projector trước replica.
- **Đổi event = đổi dữ liệu đã lưu.** D1 hết hiệu lực từ bước 2: thêm field vào `InvoiceCreatedEvent` phải cho phép
  `null` và có nhánh dự phòng (hoặc upcaster) cho event cũ. Nếu môi trường vẫn chưa có dữ liệu thật thì làm ngay.
- **Snapshot không phải replica.** `MedicalPackageRep` trong hoá đơn ghi giá lúc lập; đừng "dọn" nó cùng bảng A, và
  đừng để replay đọc giá hiện tại của catalog.
- **Gỡ replica không xoá bảng** (`ddl-auto=update`, TRAPS C9); bảng `medical_package_rep` cũ nằm lại, vô hại.
- **Đường đọc đổi** (không qua Axon Server nữa): interceptor và correlation của bus bị bỏ (TRAPS B8).

### Test và verify

- Mỗi điểm gọi được thay có test đơn vị (mock repository/port); `ExaminationViewProjector` và `InvoiceProjector` có test
  khẳng định **không** còn phụ thuộc `QueryGateway` (R16 giữ lâu dài).
- Smoke: (1) dừng `identity-service`, tạo phiếu khám ⇒ vẫn thành công (kiểm tra bác sĩ bằng replica);
  (2) dừng `booking-service`, đặt lại token cho group projection của clinical rồi khởi động lại clinical ⇒ dựng lại
  read model không lỗi, không gọi ra ngoài; (3) luồng đặt lịch → khám → thanh toán ở mục "Smoke test cuối bước 3".

---

## Smoke test cuối bước 3

1. Đặt lịch khách vãng lai: OTP → xác thực → tạo patient → tạo appointment → **1** email xác nhận.
2. Huỷ lịch → bù trừ chạy → không có email rác.
3. Hoàn tất phiếu khám → hoá đơn tự sinh đúng **một** lần (kiểm tra `SELECT count(*) FROM invoice WHERE medical_form_id = …`).
4. Thanh toán VNPay IPN → email hoá đơn **một** lần.
5. Hoàn tất khám → email kết quả **một** lần.
6. Khởi động lại toàn bộ hệ thống → **không** có email nào được gửi lại.
7. Import CSV catalog → file lên S3, package được tạo.

**Definition of Done:** xem `00-overview.md#7`.

---

## Commit của bước 3

Sau khi smoke test xanh, squash toàn bộ checkpoint `wip:` thành **một** commit (TRAPS **E1**):

```
refactor: remove cross-context commands

- query nội bộ không ra khỏi JVM (shortcut local segment) + script audit trùng query name
- VerifyEmail + CreateInvoice: event + policy thay cho command xuyên context
- notification event-driven (trừ OTP): @ProcessingGroup pin head token,
  bảng sent_notification dedupe, chặn event cũ hơn 24h
- UploadCsvFile qua outbound port
- contract chỉ còn event + query; ArchUnit R13/R14 chặn tái phạm
- dữ liệu xuyên context: replica nuôi bằng event hoặc query sau port nghiệp vụ; bỏ replica cùng service;
  projector không gọi query (ArchUnit R15/R16)
```
