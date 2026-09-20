# Bước 3 — Bỏ cross-BC command

Nhánh: `refactor/step3-no-cross-bc-commands`
Điều kiện: bước 1 + 2 đã merge.
Đọc trước: `TRAPS.md` mục **B1, B3, B4, B5**.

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
- Nếu sau này muốn vùng billing tự tính giá thay vì nhận `snapshotPrice`: nó có replica `MedicalPackageRep` +
  `GetAllPackagesInIdsQuery`, nhưng replica trễ ⇒ phải ném exception vào DLQ chứ **không** tạo hoá đơn sai giá.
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
   capability (mail/file) gọi qua outbound port".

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

- VerifyEmail + CreateInvoice: event + policy thay cho command xuyên context
- notification event-driven (trừ OTP): @ProcessingGroup pin head token,
  bảng sent_notification dedupe, chặn event cũ hơn 24h
- UploadCsvFile qua outbound port
- contract chỉ còn event + query; ArchUnit R13/R14 chặn tái phạm
```
