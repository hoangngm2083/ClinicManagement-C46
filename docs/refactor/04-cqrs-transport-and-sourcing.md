# 04 — Đường truyền và nguồn dữ liệu trong CQRS/ES (sửa D12)

> Tài liệu này **thay thế** D12 ở `00-overview.md` và mục **3.6** của `03-step3-cross-bc-commands.md`.
> Các mục 3.1–3.5 của bước 3 giữ nguyên.
> Số liệu lập ngày 2026-09-21 bằng grep trên `*/src/main/java` và bằng đọc bytecode Axon 4.11.2 trong `~/.m2`
> (`AxonServerBusAutoConfiguration`, `AxonServerQueryBus`, `AxonServerConfiguration`). Kiểm lại bằng grep
> trước khi làm từng mục.

---

## 1. Vì sao phải sửa D12

D12 trộn ba mối quan tâm độc lập vào một bộ quy tắc:

| Trục | Câu hỏi | Ai quyết |
|---|---|---|
| **Sở hữu** | dữ liệu này thuộc context nào | context map (D3, D4) — đã chốt, không đụng |
| **Nguồn** | context không sở hữu thì lấy dữ liệu ở đâu | chính sách dữ liệu (cũ: P2, P3, P4) |
| **Đường truyền** | message đi qua Axon Server hay nằm trong JVM | **cấu hình bus**, không phải chỗ gọi |

P1 ("trong một service không đi vòng bus giữa các vùng") là quy tắc của trục **đường truyền** nhưng được viết
như quy tắc kiến trúc. Giá của nó là sửa 81 điểm gọi để chữa một chi phí mạng — và F74 đã phải khoét ngoại lệ
cho đúng 81 điểm đó vì sửa xong thì mất interceptor/correlation của bus. Chi phí đường truyền phải chữa bằng
cấu hình đường truyền; chỗ gọi chỉ đổi khi **ranh giới nghiệp vụ** đổi.

Tách ba trục ra thì mỗi trục có quy tắc ngắn, kiểm được, và đổi được độc lập.

---

## 2. Trục đường truyền — Axon Server làm 4 việc, quyết riêng từng việc

| Vai trò của Axon Server | Giữ? | Lý do |
|---|---|---|
| Event store | **luôn luôn** | đây là lý do dùng Axon; bỏ nó là bỏ event sourcing |
| Phát event giữa các service | **có** | đường đi duy nhất xuyên context (mục 3) |
| Định tuyến query | chỉ cho query **xuyên context** | query nội bộ không cần ra khỏi JVM (T1) |
| Định tuyến command | **không cần** sau bước 3 | không còn command xuyên context thì không còn gì để định tuyến (T2) |

### T1 — Query nội bộ không ra khỏi JVM (một property, không sửa code)

Sự thật đã kiểm chứng bằng bytecode 4.11.2:

- `AxonServerQueryBus.query()` gọi `shouldRunQueryLocally(queryName)`, thân hàm là
  `localSegmentShortCut && queryHandlerNames.contains(queryName)`. Đúng thì đi thẳng `localSegment.query(...)`,
  **không** có gRPC.
- Bật bằng `axon.axonserver.shortcut-queries-to-local-handlers=true`. Mặc định là **false**:
  `AxonServerConfiguration` đặt field = false trong constructor, và autoconfig tạo bean bằng
  `new AxonServerConfiguration()`.
- `dispatchInterceptors.intercept(...)` và span được chạy **trước** nhánh local/remote ⇒ correlation data và
  dispatch interceptor vẫn còn nguyên. Đây chính là điều F74 lo khi từ chối "gọi thẳng", và nó không xảy ra ở
  đường này. Cái mất là hàng query trên dashboard Axon Server (metric phía server).
- `AxonServerCommandBus` **không** có cơ chế tương đương: `localSegment` của nó chỉ là đường **nhận** command
  từ Axon Server. Mọi `commandGateway.send()` đều là một vòng gRPC — đúng như nhận xét đã nêu (TRAPS B8).

Audit bắt buộc trước khi bật — `docs/refactor/smoke/audit-query-names.sh`, exit 1 là không được bật
(chạy 2026-09-21: xanh):

- không query name nào được handle ở **hơn một** service ⇒ shortcut không thể chọn nhầm handler;
- không nơi nào khai `queryName` bằng tay ⇒ query name luôn là FQN của class, và class nội bộ của một service
  thì service khác không handle được (R8);
- không nơi nào dùng `subscriptionQuery` hay `scatterGather` ⇒ không có ngữ nghĩa nhiều handler bị đổi.

Việc bật nằm ở **`03-…#3.0`**, checkpoint đầu tiên của bước 3.

Tác dụng: trong 81 điểm gọi query, khoảng **63 điểm nội bộ** thành lời gọi in-process ngay, **không sửa một
dòng code nào**, và lật lại bằng cách xoá một property. Còn lại đúng những câu hỏi thật sự xuyên context:

| Bên hỏi | Bên trả lời | Query |
|---|---|---|
| booking, clinical | identity | `ExistsStaffByIdQuery` |
| booking | identity | `ExistsDepartmentByIdQuery`, `GetExistingDepartmentIdsQuery`, `GetIdOfAllDepartmentQuery` |
| clinical | booking | `ExistsPatientByIdQuery`, `ExistsServiceByIdQuery`, `GetPatientByIdQuery`, `GetAppointmentByPatientIdAndDateQuery`, `GetInvoiceDetailsByIdQuery` |
| platform | booking | `GetAppointmentDetailsByIdQuery`, `GetInvoiceDetailsByIdQuery` |
| platform | clinical | `GetExamDetailsByIdQuery` |
| booking | clinical | `GetAllMedicalFormsQuery`, `GetMedicalFormByIdQuery` |
| identity | clinical | `GetQueueSizeQuery` |

Đúng danh sách này là đầu vào của mục 3 (replica hay port) — không phải 81 điểm.

> Ghi chú: `GetServiceByIdQuery` khai báo trong `booking-contract` nhưng **chỉ** clinical gửi và **chỉ** clinical
> trả lời (từ `ServiceRepView`). Đây là query nội bộ của clinical đặt nhầm chỗ, không phải câu hỏi xuyên context.

### T2 — Command bus cục bộ, sau khi service không còn nhận command từ ngoài

Service nào đang **nhận** command của service khác (grep 2026-09-21):

| Service | Command nhận từ ngoài | Đổi bus được khi nào |
|---|---|---|
| clinical | **không có** | **ngay bây giờ** |
| identity | `VerifyEmailCommand` (booking) | sau 3.1 |
| booking | `CreateInvoiceCommand` (clinical) | sau 3.2 |
| platform | 6 command (booking, clinical, identity) | sau 3.3 + 3.4 |

Cách làm: khai báo một bean `CommandBus` `@Primary` **không** mang qualifier `localSegment`; autoconfig tự lùi
nhờ `@ConditionalOnMissingQualifiedBean(qualifier = "!localSegment", beanClass = CommandBus.class)` trên
`axonServerCommandBus`.

Chọn loại bus — khác biệt nằm ở transaction, không ở tốc độ:

| | `AxonServerCommandBus` (nay) | `AsynchronousCommandBus` | `SimpleCommandBus` |
|---|---|---|---|
| Ra khỏi JVM | có | không | không |
| Thread xử lý | thread khác | thread khác (executor) | **thread của người gọi** |
| Transaction | riêng | riêng | **nhập vào transaction của người gọi** |

⇒ dùng **`AsynchronousCommandBus`**. `SimpleCommandBus` đổi ngữ nghĩa thật: command gửi từ saga sẽ chạy trong
chính transaction xử lý event của saga, handler ném exception là kéo cả event handling rollback rồi rơi vào DLQ
(liên quan TRAPS **B7**: saga đang dùng `send`, không phải `sendAndWait`).

**🔴 Ràng buộc phải ghi vào vận hành:** bỏ Axon Server khỏi đường command là bỏ định tuyến theo aggregate id.
Từ 2 instance cùng service trở lên, hai instance có thể load cùng một aggregate ⇒ `ConcurrencyException` lúc
append (không hỏng dữ liệu, nhưng phải retry). Hôm nay compose chạy 1 instance/service nên an toàn; đổi bus là
**khoá scale = 1** cho tới khi có retry trên command dispatch.

Phải verify trong một spike, **không được giả định**: `@CommandHandler` có đăng ký vào bean bus mới không;
`CorrelationDataInterceptor` còn không; `@Retryable` và DLQ có đổi hành vi không; mất gì trên dashboard.

### T3 — Quy tắc của trục đường truyền

> Chi phí đường truyền không bao giờ là lý do để sửa chỗ gọi. Message nội bộ không được ra khỏi JVM, và đó là
> **cấu hình**. Chỗ gọi chỉ đổi khi ranh giới nghiệp vụ đổi.

---

## 3. Trục nguồn dữ liệu — port công bố **bảo đảm**, adapter chọn **cơ chế**

> ⚠️ **S2 (cặp `@StaleTolerant` / `@RequiresFreshData`) và R17 đã bị `05-…#D5` bỏ**: trong 14 câu hỏi xuyên
> context, ~13 bắt buộc là stale-tolerant nên annotation không mang thông tin. Việc nó bảo vệ được thay bằng
> ranh giới package (R16a/R16b). S1, S3–S7 và bảng chính sách bên dưới giữ nguyên.

Yêu cầu: application chỉ cần biết "câu hỏi này có câu trả lời", còn lấy từ replica hay hỏi context kia là việc
của repository/adapter. Để điều đó chạy được, port phải thoả ba điều:

**S1 — Port nói ngôn ngữ của bên hỏi.** Tham số và kiểu trả về là id/record của chính context đang hỏi, không
phải DTO trong contract của context kia. Nếu để lọt DTO của contract vào `application` thì đổi cơ chế là đụng
caller, và R15 không kiểm được.

**S2 — Port công bố bảo đảm, không công bố cơ chế.** Hai mức, đánh dấu bằng annotation ở
`platform-starter` (`com.clinic.c46.platform.starter.port`):

| Annotation | Nghĩa | Hệ quả |
|---|---|---|
| `@StaleTolerant` | câu trả lời có thể trễ vài trăm ms | **luôn trả lời được**, kể cả khi context kia sập |
| `@RequiresFreshData` | phải là dữ liệu mới nhất tại thời điểm hỏi | **hỏng khi context kia sập**; phải có lý do ghi kèm |

Mức bảo đảm thuộc về port chứ không thuộc adapter, vì "mỗi loại dữ liệu một cơ chế" là quyết định thiết kế
**một lần cho mỗi câu hỏi**. Cơ chế (replica / query / REST sau này) vẫn nằm trong adapter và đổi được mà không
ai biết. Nói cách khác: **độ tươi là một phần của câu hỏi, cách lấy thì không.**

**S3 — Một port, một adapter, adapter ôm trọn chính sách:** chọn nguồn, timeout, map lỗi sang exception nghiệp
vụ của bên hỏi, và xử lý replica trễ (`TransientDataNotReadyException` + `@Retryable`, TRAPS **B10**).
Application service không thấy `QueryGateway`, không thấy `@Retryable`, không thấy tên bảng replica.

```java
// clinical: application/port/out — a business question; says nothing about replicas or Axon
@StaleTolerant
public interface PatientDirectory {
    boolean exists(String patientId);
    Optional<PatientSummary> find(String patientId);   // PatientSummary: clinical's own record
}
```

```java
// clinical: infrastructure/adapter/out/patient — the only place that knows where the data comes from
@Component
@RequiredArgsConstructor
class ReplicaPatientDirectory implements PatientDirectory {
    private final PatientRepRepository patients;   // fed by booking's Patient* events
    ...
}
```

Đổi replica → query → REST về sau chỉ là thay class trong `adapter/out`; `application` không đổi một dòng.

### Bảng chính sách (thay P1–P4)

| Hỏi cái gì | Trả lời |
|---|---|
| Dữ liệu context mình, cùng service | đọc read model của mình. **Không** port, **không** replica |
| Dữ liệu context khác, dùng cho danh sách / join / projection / kiểm tra tồn tại thường xuyên | replica nuôi bằng event, đọc sau port `@StaleTolerant` |
| Dữ liệu context khác, câu hỏi hiếm và phải mới nhất | query sau port `@RequiresFreshData` |
| Dữ liệu context khác, dùng **trong projector** | **chỉ** `@StaleTolerant`, và replica phải **cùng processing group** với projector |
| Câu hỏi giữa hai vùng của cùng một service | gọi thẳng application service của vùng kia, **hoặc** để nguyên trên query bus (T1 đã bỏ vòng mạng). **Không** tạo replica |

### Bốn quy tắc bổ sung (khoảng trống của D12 cũ)

**S4 — Replica đòi hợp đồng vòng đời đủ.** Nuôi replica bằng `XCreatedEvent` thì owner phải công bố cả update
và delete trong cùng contract; thiếu một nhánh là replica lệch vĩnh viễn và không ai phát hiện.
Hôm nay còn thiếu: `PatientDeletedEvent` (đang nội bộ booking) cho `PatientRep` mà clinical sắp dựng;
`StaffCreatedEvent`/`StaffDeletedEvent` (đang nội bộ identity) cho `DoctorRepView`.
Công bố một event để nuôi replica là **một cam kết của owner**, không phải tiện tay thêm.

**S5 — Replica là read model của bên tiêu thụ, không phải bản sao bảng của owner.** Chỉ chứa field mà use case
của bên tiêu thụ cần, đặt tên theo ngôn ngữ bên tiêu thụ, và không bao giờ được phơi ra API như thể đó là dữ
liệu của owner.

**S6 — Snapshot không phải replica** (F75, giữ nguyên). `MedicalPackageRep` trong hoá đơn là giá tại lúc lập
hoá đơn: nó là dữ liệu **của chính booking**, phải đến từ event, và replay không được đọc lại giá hiện tại.

**S7 — Một read model, một người ghi.** Đúng một projector (một processing group) ghi vào một bảng view;
không controller/service nào ghi thẳng. Vi phạm đã biết: `deleteAppointment()` gọi
`appointmentViewRepository.deleteById()` (đã ghi ở `02-…#S2.2` mục 6).

---

## 4. Command — quy tắc mô hình hoá

- Command = yêu cầu đổi trạng thái **một aggregate trong chính context đó**. Không xuyên context (bước 3).
- Trong một context, đừng dùng command như lời gọi hàm giữa hai vùng. Ba trường hợp đúng:
  phản ứng nghiệp vụ ⇒ **event + policy**; cùng một use case ⇒ **gọi thẳng application service**;
  đúng là một aggregate khác ⇒ **command gửi từ application service/saga**.
- 🔴 Kiểm tra bằng query rồi mới gửi command chỉ có giá trị **tư vấn**: giữa lúc hỏi và lúc ghi, câu trả lời có
  thể đã sai (TOCTOU), và nó tốn thêm vòng bus. Tính đúng đắn phải nằm ở aggregate hoặc ràng buộc DB.
  Ví dụ hiện có: `SlotServiceImpl.create` làm 2 query + 1 command cho một việc hoàn toàn nội bộ booking.

---

## 5. ArchUnit

| # | Rule | Nội dung |
|---|---|---|
| R15 | `applicationDoesNotUseOtherContractQueries` | class trong `..application..` không phụ thuộc `com.clinic.c46.<other>.contract..`; chỉ `..infrastructure.adapter.out..` được. Thêm dạng `freeze`, store co lại dần theo mục 6 |
| R16 | `projectorsDoNotCallOut` | class có method `@EventHandler` không phụ thuộc `QueryGateway`, **và** không phụ thuộc type gắn `@RequiresFreshData` |
| R17 | `portsDeclareTheirGuarantee` | interface trong `..application.port.out..` phải gắn đúng một trong `@StaleTolerant` / `@RequiresFreshData` |

R13, R14 ở `03-…#3.5` giữ nguyên.

---

## 6. Ảnh hưởng tới kế hoạch

| Việc | Ở đâu | So với kế hoạch cũ |
|---|---|---|
| Bật shortcut query + audit trùng query name + đo trước/sau | bước 3, mục **3.0** — checkpoint đầu tiên, làm trước 3.1 | **mới** |
| 3.6.a — gỡ replica của dữ liệu cùng service (`MedicalPackageRepView`, `ServiceRepView`, query `ExistsMedicalPackageById` khai báo hai lần) | bước 3 | **giữ nguyên** (đây là lỗi mô hình, không phải chi phí mạng) |
| 3.6.b — viết lại 81 điểm gọi nội bộ | bước 3 | **bỏ phần đường truyền**; chỉ còn: dọn query đặt nhầm contract, gỡ query trùng tên, và những chỗ gọi thẳng làm code dễ đọc hơn |
| 3.6.c — replica xuyên context | bước 3 | giữ, **thêm S4** (hợp đồng vòng đời đủ) |
| 3.6.d — port cho query xuyên context | bước 3 | giữ, **thêm S1–S3** (port mang bảo đảm, adapter ôm chính sách) |
| 3.6.e — projector không gọi query | bước 3 | giữ |
| 3.6.f — dọn contract + ArchUnit | bước 3 | thêm R17 |
| Command bus cục bộ | **sau** bước 3, từng service một, clinical trước | **mới** |

Việc nặng nhất của 3.6 cũ (81 điểm gọi) biến mất; việc còn lại là 14 câu hỏi xuyên context ở bảng T1 — đúng
phạm vi mà chính sách dữ liệu nên nói tới.

---

## 7. Bẫy

- **Shortcut query đổi thứ tự lỗi.** Query nội bộ không còn đi qua Axon Server nên không còn timeout/backpressure
  của server; handler chậm sẽ giữ thread của người gọi lâu hơn. Đo lại các endpoint nặng.
- **Shortcut chỉ đúng khi không có trùng query name.** Thêm một handler ở service B cho query name mà service A
  cũng handle là đổi hành vi ngầm (A luôn tự trả lời). Audit này phải chạy lại mỗi lần thêm query vào contract.
- **`@StaleTolerant` không có nghĩa là im lặng nuốt lỗi.** Replica chưa có dữ liệu vẫn phải phân biệt "chưa tới"
  (`TransientDataNotReadyException` + retry ngắn) với "không tồn tại" (lỗi nghiệp vụ).
- **`@RequiresFreshData` là một phụ thuộc runtime.** Mỗi port loại này phải trả lời được: context kia sập thì
  use case này hỏng thế nào, và đó có chấp nhận được không. Nếu không, đổi sang replica.
- **Đổi bus là đổi transaction** (T2), không chỉ đổi tốc độ. Test saga trước/sau bằng `SagaTestFixture`.
- Các bẫy cũ còn nguyên: TRAPS **B3/B4** (đổi package/group = replay), **B9** (field transient của saga),
  **B10** (`@Retryable` chờ replica), **C9** (`ddl-auto=update` không xoá bảng replica cũ).

---

## 8. Verify

```bash
docker compose --env-file infrastructure/env/.env -f infrastructure/docker/docker-compose.yml \
  -f infrastructure/docker/docker-compose.dev.yml up -d
```

- T1, đo trước và sau khi bật shortcut: p95 của `GET /api/slot`, `POST /api/slot`,
  `GET /api/appointments/{id}`; dashboard `:8024` tab Queries không còn đếm query nội bộ; event store vẫn
  nhận event bình thường.
- Audit trùng query name: `docs/refactor/smoke/audit-query-names.sh` phải exit 0. Chạy lại mỗi lần thêm query
  vào contract, không chỉ lúc bật shortcut.
- Mỗi port mới có test đơn vị mock repository/adapter; `ExaminationViewProjector` và `InvoiceProjector` có test
  khẳng định không còn phụ thuộc `QueryGateway` (R16 giữ lâu dài).
- Smoke test của bước 3 (`03-…#Smoke test cuối bước 3`) giữ nguyên, thêm: dừng identity ⇒ tạo phiếu khám vẫn
  chạy (port `@StaleTolerant`), và một use case `@RequiresFreshData` báo lỗi nghiệp vụ rõ ràng chứ không treo.
