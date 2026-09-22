# 05 — Bước 2.5: layout adapter, read side phân tầng, phân quyền

Nhánh: `refactor/step2-hexagonal` (nối tiếp, trước khi squash bước 2)
Đọc trước: `02-step2-archunit-hexagonal.md` (layout hiện hành), `04-cqrs-transport-and-sourcing.md` mục 3 và 5.

Tài liệu này **thay thế**: layout đích ở `02-…#Layout chuẩn`, và mục **3 (S2, R17)** của `04-…` —
cặp annotation `@StaleTolerant`/`@RequiresFreshData` bị bỏ, xem D5. Mục T1, T2, T3 và phần 4 của `04-…`
giữ nguyên.

Mục tiêu: chốt một layout duy nhất *và* một đường đọc duy nhất, để phân quyền có chỗ đứng.
Khác bước 2 ở chỗ: bước 2 chỉ dời file, bước 2.5 đổi cả đường đi của dữ liệu đọc.

---

## 0. Vì sao phải có bước 2.5

Bước 2 dừng lại ở "một layout", nhưng ba câu hỏi chưa ai trả lời, và ArchUnit đang **ghi nhớ sự bất đồng
thay vì giải quyết nó**:

- `@QueryHandler` nằm hai nơi (9 ở `application/handler/query`, 10 ở `infrastructure/adapter/query`), R12
  đóng băng 10 vi phạm. [F77](FINDINGS.md) ghi lý do thật: chúng ở `infrastructure` **vì dùng mapper ở
  `infrastructure/adapter/helper`** — rule bị bẻ cong để chiều một phụ thuộc, không phải vì ai chọn trường phái.
- `adapter/` là ngăn kéo tạp: chỉ 1 trong 4 out-adapter nằm dưới `adapter/out`.
- Không có chỗ nào đặt được luật "bác sĩ chỉ xem phiếu khám của mình", vì controller gọi thẳng `QueryGateway`.

Ba việc này là một việc.

---

## 1. Quyết định

### D1 — Layout adapter theo công nghệ, bỏ `in`/`out`

Hướng vào/ra không còn là trục chia package. Trục chia là **công nghệ của adapter**, và config của một
adapter nằm trong chính adapter đó.

```
infrastructure/
├── adapter/
│   ├── persistence/
│   │   ├── jpa/{projection, projector, config}
│   │   └── redis/{...,  config}
│   ├── rest/{controller, request, response}
│   ├── ws/{controller, dto, config}
│   ├── axon/query/                  # @QueryHandler mỏng
│   └── external/<context>/          # adapter hỏi context khác
└── (không còn config tập trung ở đây)
```

Ngoại lệ **duy nhất** cho "config nằm cùng adapter": config của **cả process** (security chain, CORS,
OpenAPI, bootstrap) nằm ở `com.clinic.c46.<context>.infrastructure.config`, ngang hàng với các vùng.
Lý do: hôm nay filter chain HTTP của cả clinical-service nằm trong `workflow/infrastructure/config/ws/` —
không ai đi tìm "clinical được bảo vệ thế nào" mà mò vào package WebSocket của một vùng nghiệp vụ.

**Spring Data repository vẫn ở `application/port/out`** ([F78](FINDINGS.md), R5 giữ nguyên). Đây là điểm
duy nhất khác sơ đồ đề xuất ban đầu, và là điều kiện để D2 chạy được: read service ở `application` gọi
repository, nếu interface nằm ở adapter thì `application → infrastructure`. Hai lối thoát kia đều tệ hơn —
bọc port cho mỗi repository là chính cái [F70](FINDINGS.md) đã bác, còn nới R1 thì R1 thành trang trí.
`adapter/persistence/*` giữ `projection`, `projector`, `config` và **implement viết tay** (tiền lệ đang
chạy: `QueueViewRepository` ↔ `RedisQueueViewRepositoryImpl`).

**`adapter/external/` thay chỗ của `adapter/out`** trong R15/R16 ở `04-…`: đó là nơi duy nhất được phụ thuộc
contract của context khác.

### D2 — Read side phân tầng như write side (phương án B)

`adapter/axon/query/*QueryHandler` mỏng; logic đọc (paging, specification, mapping) nằm ở `application`.

Lý do chọn B chứ không phải "read side là infrastructure toàn phần": **phân quyền theo dòng**. Luật kiểu
"bác sĩ chỉ xem phiếu khám của mình" là luật nghiệp vụ, phải nằm ở application và được `@PreAuthorize` canh
trên **implementation của service**. Đi kèm: không tách service riêng cho read/write.

Hệ quả bắt buộc: `SpecificationBuilder`/`PageAndSortHelper` được gọi **trong read service**, không phải trong
controller — vì đó chính là chỗ vị từ phân quyền được AND vào. Controller tự dựng `Specification` nghĩa là
ngày thêm luật phải sửa từng endpoint. Read service là bắt buộc kể cả khi nó chỉ là 3 dòng pass-through.

### D3 — Controller gọi thẳng application service; query bus **chỉ** cho xuyên context

> ⚠️ **Tiền đề của D3 đã bị gỡ ở mục 8.8**: danh tính người gọi nay đi kèm command/query dưới dạng Axon metadata
> và được dựng lại thành `Authentication` ở service đích, nên `@PreAuthorize` chạy được cả trên thread của bus.
> Bảng bên dưới vẫn đúng về *thói quen* (controller không nên vòng qua bus), nhưng lý do "bus không mang quyền"
> thì không còn.

`SecurityContextHolder` là ThreadLocal. Query đi qua `QueryGateway` được xử lý trên thread khác ⇒
`@PreAuthorize` thấy **không có ai**. Nên:

| Đường | Dùng cho | Phân quyền |
|---|---|---|
| controller → application service | người dùng cuối | có (`@PreAuthorize` + vị từ theo dòng) |
| `@QueryHandler` trên bus | service khác hỏi | **không** — system-to-system, không mang quyền người dùng |

Quy tắc này giải quyết luôn **điểm 5** (một câu hỏi hai shape theo transport): HTTP không còn đi đường bus,
nên không còn chuyện đó.

Cả hai đường chia chung một lớp đọc không phân quyền (`*ViewReader`) để mapping chỉ có một bản.

### D4 — Vị từ phân quyền phải là cột trên read model

Không được tra cứu xuyên service từng dòng. Dữ liệu cần để quyết "ai được xem gì" phải có sẵn trên read
model, đến từ event. Ví dụ đã làm: `ExamView.createdByStaffId` đến từ `MedicalFormCreatedEvent` →
`ExaminationCreatedEvent`, không phải một query hỏi clinical "ai tạo phiếu này".

### D5 — Bỏ `@StaleTolerant` / `@RequiresFreshData` và R17

Thay thế mục 3-S2 và R17 của `04-…`.

Lý do: trong 14 câu hỏi xuyên context ở bảng T1, nhóm `Exists*` **bắt buộc** là stale-tolerant chứ không
phải lựa chọn — chính `04-…#4` đã chứng minh hỏi-rồi-mới-gửi-command chỉ có giá trị tư vấn (TOCTOU), nên độ
tươi không mua được tính đúng đắn. Nhóm `Get*Details` thì đúng ra phải đi bằng payload của event kích hoạt.
Còn đúng **một** câu hỏi thật sự nóng: `GetQueueSizeQuery`. Một annotation mà ~13/14 mang cùng giá trị thì
không mang thông tin, và R17 ("mọi port phải gắn một trong hai") thành nghi lễ.

Cái nó bảo vệ — projector không được đọc dữ liệu tươi xuyên context — giữ lại bằng **ranh giới package**,
mạnh hơn vì không có annotation để quên dán:

| # | Rule |
|---|---|
| R16a | class có method `@EventHandler` không phụ thuộc `QueryGateway` |
| R16b | class có method `@EventHandler` không phụ thuộc `..adapter.external..` |

Vi phạm đã biết cần dọn: `InvoiceProjector` gọi `GetAllPackagesInIdsQuery` + `GetMedicalFormByIdQuery`
([F75](FINDINGS.md) — dựng lại hoá đơn đọc **giá hiện tại** thay vì giá lúc lập),
`ExaminationViewProjector` gọi `GetPatientByIdQuery`.

### D6 — Role: một vốn từ vựng, một nguồn

Role của **account** là sai và đã bị xoá. Vốn từ vựng duy nhất là `Role{DOCTOR:0, RECEPTIONIST:1,
MANAGER:2, ADMIN:3}`, nằm ở `identity-contract` vì đó là từ vựng của claim `role` mà **mọi** service phân
quyền theo. Nguồn duy nhất là **staff record**; account mượn role của staff nó thuộc về. Account không có
staff ⇒ không có quyền gì (fail closed).

Kéo theo: ADMIN là một *staff role*, nên `CreateStaffRequest` nhận 0–3 (trước chặn ở 2 — chính là lý do
admin từng phải tồn tại như account không staff), và admin đầu tiên được seed **qua `StaffService`** thay vì
ghi thẳng bảng `account`.

### D7 — Identity: CQRS có chọn lọc

> ⚠️ **Kết luận về `account` đã bị đảo ở mục 8.4**: account quay lại event sourcing, với chính tên đăng nhập làm
> aggregate identifier. Lập luận bên dưới vẫn đúng cho `staff` và `department`.

Luật: **event-source cái mà context khác tiêu thụ, hoặc nghiệp vụ cần lịch sử. Còn lại là CRUD.**

| Trong identity | Kết luận |
|---|---|
| `staff`, `department` | giữ event sourcing — clinical dựng `DoctorRepView`, booking hỏi department; `04-…#S4` còn đòi bổ sung event vòng đời |
| `account` | **chuyển CRUD**: xoá `AccountAggregate`, `AccountCreatedEvent`, `AccountProjection`, `passwordCache` |

Lý do cho `account`: không context nào ngoài identity hỏi về account; invariant duy nhất là "tên đăng nhập
không trùng" mà **unique constraint ở DB làm tốt hơn aggregate + query TOCTOU**; và password về bản chất
không đưa vào event store được. Chuyển sang CRUD **xoá bỏ** vấn đề `passwordCache` thay vì thiết kế lại nó,
và để lại đúng một người ghi vào bảng `account`.

### D8 — Điểm 5: hai type, một mapping

DTO của contract và DTO nội bộ **giữ riêng** — hai consumer, hai nhịp đổi, hai luật tương thích. Cái phải
dùng chung là **nguồn sự thật và logic mapping**, không phải kiểu trên dây. Không chấp nhận:

- hai type khác nhau do vô tình (`AppointmentDetailsDto` ×2 trùng tên, phải viết FQN giữa thân hàm);
- hai *query* cho một câu hỏi **khi chúng cùng ngữ nghĩa** — nhưng `GetPatientByIdQuery` (đòi phải có) và
  `GetPatientOptByIdQuery` (chấp nhận vắng) là **hai ngữ nghĩa thật**, giữ cả hai, chỉ gộp phần map;
- web DTO làm kiểu trả về của `@QueryHandler` (`AppointmentsPagedResponse`, `SlotsPagedResponse`).

---

## 2. ArchUnit: rule đổi gì

| # | Trước | Sau |
|---|---|---|
| R6 | `@Entity` ở `..infrastructure.persistence..` | `..adapter.persistence..` |
| R7 | `@RestController` ở `..infrastructure.adapter.in.web..` | `..adapter.rest..` |
| R12 | `*QueryHandler` ở `..application.handler.query..` | `..adapter.axon.query..` — **bỏ freeze**, 10 vi phạm biến mất khi dời |
| R15 | chỉ `..adapter.out..` được phụ thuộc contract khác | `..adapter.external..` |
| R16 | projector không phụ thuộc type `@RequiresFreshData` | tách R16a + R16b (D5) |
| R17 | port phải gắn annotation bảo đảm | **xoá** |
| R18 | — | **mới**: chữ ký `..application.port.in..` chỉ tham chiếu `application/**`, `domain/**`, JDK |
| R19 | — | **mới**: class có `@QueryHandler` không phụ thuộc `org.springframework.data..` (ép nó mỏng) |
| R20 | — | **mới**: class có `@EventHandler` phải có `@ProcessingGroup` |

R18 giết cả hai chiều rò rỉ DTO trong một rule và là thứ gỡ khoá R12 (xem mục 4).

---

## 3. Đã triển khai — lát cắt dọc làm mẫu

Làm **trong layout hiện tại** nhưng **theo hình dạng D2/D3**, để diff nói về đường đọc và phân quyền chứ
không lẫn với việc dời package. Dời package làm sau, hàng loạt, cơ học.

### 3.1 `platform-starter` — phần dùng chung cho cả 4 service

- `security/AuthHeaders` + `GatewayAuthenticationFilter`: biến `X-Auth-*` của gateway thành `Authentication`.
  Gateway đã strip mọi bản sao client gửi nên service tin được. Không đăng ký thành bean (bean `Filter` sẽ
  bị nhét cả vào servlet chain); mỗi service tự thêm vào `SecurityFilterChain`.
- `security/CallerContext`: application hỏi "ai đang gọi" mà không đụng `SecurityContextHolder` ⇒ luật phân
  quyền unit-test được, và đổi nguồn danh tính không đụng caller.
- `security/SecurityExceptionHandler`: **bắt buộc** — `AccessDeniedException` là `RuntimeException`, không có
  nó thì `BaseGlobalExceptionHandler` trả **400** cho một request bị từ chối.
- Spring Security khai `optional` ⇒ booking và platform (chưa dùng) không bị kéo theo;
  `PlatformSecurityAutoConfiguration` tự tắt bằng `@ConditionalOnClass`.

### 3.2 clinical — "bác sĩ xem phiếu của mình, lễ tân xem phiếu mình mở"

- `clinical/infrastructure/config/SecurityConfig` (chuyển ra gốc service theo D1), `@EnableMethodSecurity`,
  `STATELESS`. URL rule vẫn mở: **endpoint được bảo vệ bằng `@PreAuthorize` trên application service, không
  bằng path pattern**.
- `ExaminationReadService` (port/in) + impl mang `@PreAuthorize`, nhận `ExamSearchCriteria` (DTO của
  application — R18).
- `ExamVisibilityPolicy`: ADMIN/MANAGER xem tất cả, DOCTOR xem phiếu mình viết kết quả, RECEPTIONIST xem
  phiếu mình mở, còn lại không gì. Không có staffId ⇒ chỉ role toàn phòng khám mới xem được.
- `ExamViewReader`: mapping dùng chung, **không** phân quyền. `ExaminationQueryHandler` (platform hỏi để gửi
  mail) đi qua đây; controller đi qua read service. Đây là cách né bẫy thread ở D3.
- `ExamMapper` dời từ `infrastructure/adapter/helper` lên `application` — **đúng thứ F77 nói đang chặn R12**,
  và dời sạch không vướng gì.
- Xoá `SearchExamsQuery` (chỉ controller gửi). `GET /examination/{id}` giờ trả **404** khi không thấy.
- `createdByStaffId` chạy suốt `CreateMedicalFormCommand` → `MedicalFormCreatedEvent` → saga →
  `CreateExaminationCommand` → `ExaminationCreatedEvent` → `ExamView` (D4). Lấy từ `CallerContext` **trong
  application service**, không từ request body, nên không giả mạo được.
- Vá kèm: saga không set `medicalFormId` khi tạo examination ⇒ `ExamView.medicalFormId` luôn null.

### 3.3 identity — role và ranh giới DTO

- `Role` lên `identity-contract`; `StaffRoles` (port/in của vùng staff) cho vùng auth hỏi thẳng, không vòng
  bus (`04-…#4`).
- Xoá cột `role` khỏi `Account`, `CreateAccountCommand`, `AccountCreatedEvent`, `CreateAccountRequest`.
- `AdminAccountInitializer` (ở `identity/infrastructure/config`) seed admin qua `StaffService` — xoá luôn
  đường ghi read model trực tiếp thứ ba.
- `TokenIssuer` (port/out) đặt tên theo việc chứ không theo JWT; `JwtService` thành adapter.
  `accountNameOfValidRefreshToken` gộp extract + validate thành một câu hỏi một câu trả lời.
- `application/dto/` cho auth (`CreateAccountInput`, `LoginInput`, `IssuedTokens`, `AccountInfo`);
  `AuthController` làm phần map.

**Kết quả đo được: store R1 của identity co từ 48 xuống 1 dòng**, và dòng còn lại đúng là
`AccountAggregate → AccountProjection.storePassword` — việc của D7.

---

## 4. 🔴 Bẫy mới phát hiện

### B11 — Freeze store lưu **số dòng**, nên sửa file là vỡ freeze

Mỗi dòng store có dạng `… in (AuthServiceImpl.java:39)`. Sửa bất kỳ file nào đang có vi phạm đóng băng sẽ
làm lệch số dòng ⇒ ArchUnit báo **vi phạm mới** dù không thêm gì.

Đây là tính chất tốt trá hình: nó biến freeze store thành **quy tắc hướng đạo sinh bắt buộc** — đụng vào file
nào thì phải vá nợ của file đó. Đừng chữa bằng cách ghi lại store; hãy vá. Bằng chứng: vá đúng một nguyên
nhân (ranh giới DTO của auth) làm 47/48 dòng biến mất.

### B12 — Class do IDE biên dịch trong `target/` gây đỏ giả

ECJ (compiler của IDE) đặt tên lambda là `lambda$0`, javac đặt `lambda$<method>$0`. ArchUnit chỉ quy vi phạm
trong lambda về method bao ngoài khi tên có dạng javac. Store ghi từ build javac chứa
`SlotQueryHandler.handle(...)`; đọc class do ECJ dựng thì thấy `SlotQueryHandler.lambda$0(...)` ⇒ báo mới,
**và `FreezingArchRule` còn tự xoá dòng cũ khỏi store**.

Quy tắc: **luôn `mvn clean` trước khi tin một rule freeze bị đỏ**, và không bao giờ commit diff
`archunit_store` sinh ra từ lần chạy không clean.

### B13 — `SecurityContext` không qua được thread của query bus

Đã xử lý bằng D3. Ghi lại để không ai "tiện tay" cho controller gọi query bus trở lại: `@PreAuthorize` trên
service sẽ thấy anonymous và từ chối, hoặc tệ hơn là lọt nếu ai đó gỡ annotation cho "hết lỗi".

### B14 — Cửa sổ "chưa có dữ liệu" đang mở

Hôm nay event store trống, nên đổi package/processing group, đổi shape event, xoá aggregate đều **miễn phí**.
Cửa sổ này đóng ngay khi có dữ liệu thật. Mọi việc ở mục 5 có chữ "event" hoặc "processing group" nên làm
trước thời điểm đó.

---

## 5. Sub-step

Cách chạy từng phiên: `PROMPTS.md` (mục 1–4 và mục **2.5**). Dưới đây `MVN` viết tắt cho

```bash
mvn -Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full
```

và **mọi lệnh verify đều phải có `clean`** (TRAPS **B12**).

### 5.0 Điều kiện trước khi giao phiên đầu tiên

1. **Commit lát cắt 2.5 hiện có.** Agent cần cây sạch và một điểm lùi (`PROMPTS.md` mục 4).
2. **Smoke test D3 trong compose** (mục 7). Nếu đường phân quyền sai thì mọi sub-step sau xây trên cát.
   Điểm chết người: `GetExamDetailsByIdQuery` trên bus **không** được bị `@PreAuthorize` chặn — sai là
   platform-service im lặng không gửi mail kết quả khám, và không unit test nào bắt được.
3. **Báo frontend 4 thay đổi phá tương thích** ở mục 6.

### 5.1 Bảng sub-step

| Sub-step | Nội dung | Ngưỡng file (TRAPS E7) | Rủi ro |
|---|---|---|---|
| **S2.5.1** | R18/R19/R20 vào `platform-archunit`, freeze R18/R19 ở mức hiện tại | ~2 file code + 4 store | Thấp |
| **S2.5.2a** | booking: ranh giới DTO **+** tách read side | ≤15 file sửa logic | Trung bình |
| **S2.5.2b** | clinical: như trên (vùng `workflow`; `examination` đã làm mẫu) | ≤15 | Trung bình |
| **S2.5.2c** | platform: như trên + `NotificationControllerImpl` đổi tên (R7) | ≤15 | Trung bình |
| **S2.5.2d** | identity vùng `staff`: DTO của application đang bind `@RequestBody` | ≤10 | Thấp |
| **S2.5.3** | Dời package theo D1, đổi R6/R7/R12/R15, bỏ freeze R12, gom 3 out-adapter | cơ học: **0 file sửa logic** | Trung bình |
| **S2.5.4** | Gộp mapping `GetPatientByIdQuery`/`GetPatientOptByIdQuery` | ≤6 | Thấp |
| **S2.5.5** | `@Retryable` chết trong `AppointmentQueryHandler` | ≤4 | Thấp |
| **S2.5.6** | `QueueItemQueryHandler` 233 dòng → assembler ở application | ≤8 | Trung bình |
| **S2.5.7** | identity `account` → CRUD, xoá `passwordCache` (D7) | ≤12 | **Cao — không giao model nhỏ** |

🔴 **Thứ tự 5.1 → 5.2* → 5.3 là bắt buộc.** Dời package trước khi vá ranh giới DTO sẽ làm mọi store vỡ
cùng lúc, và lối thoát duy nhất còn lại đúng là thứ bị cấm ở **B11**.

🔴 **Vì sao 2a–2d gộp hai việc vào một phiên:** store lưu số dòng (B11), nên chạm một file hai lần là vỡ
freeze hai lần. Ranh giới DTO và tách read side đụng cùng bộ file (`port/in`, handler, controller) — phải
làm một lượt.

### 5.2 Chi tiết

**S2.5.1 — ba rule mới.** Chỉ sửa `platform-archunit` và store của 4 service.

- `R18 portInSignaturesStayInside` — kiểu tham số và kiểu trả về của method trong `..application.port.in..`
  chỉ được nằm trong `..application..`, `..domain..` hoặc JDK.
- `R19 queryHandlersDelegate` — class có method `@QueryHandler` không phụ thuộc `org.springframework.data..`
  (ép handler mỏng, D2).
- `R20 eventHandlersPinTheirProcessingGroup` — class có method `@EventHandler`/`@SagaEventHandler` phải có
  `@ProcessingGroup`. Hôm nay đã đủ 100%, rule này giữ cho cái tiếp theo không quên.

R18, R19 **freeze**; R20 phải xanh ngay. Đây là sub-step **duy nhất** được dùng
`-Darchunit.freeze.store.default.allowStoreCreation=true`. Ghi store xong phải chạy lại lần hai (`clean`) và
so sánh hai bản — `CLAUDE.md` và B12.

Verify: `MVN -pl platform-archunit,booking-service,identity-service,platform-service,clinical-service clean test`
→ 4 `*ArchitectureTest` xanh; `git status` chỉ có `platform-archunit` + 3 file store mới mỗi service.

---

**S2.5.2a/b/c/d — ranh giới DTO + tách read side, mỗi service một phiên.**

Mẫu đã làm: `clinical/examination` (`ExaminationReadService` + `ExamViewReader` + handler mỏng,
`ExamMapper` dời lên `application`). Đọc 4 file đó trước khi làm service khác.

Mỗi phiên làm đủ ba việc cho **một** service:

1. Mọi interface ở `application/port/in` chỉ nhận/trả record của `application/dto` hoặc `domain`; controller
   làm phần map (R18 co lại).
2. Mapper đang ở `infrastructure/adapter/helper` dời lên `application` (đây là thứ F77 nói đang chặn R12).
3. Mỗi `@QueryHandler` tách thành: `*ViewReader`/read service ở `application` (paging, specification,
   mapping) + handler mỏng chỉ uỷ quyền (R19 co lại). Controller gọi **thẳng** read service, không qua
   `QueryGateway` (D3).

Điểm đã biết cho từng service:

- **booking** (nặng nhất, R1=30): `SlotService.create(CreateSlotRequest)` và `update(…, UpdateSlotMaxQuantityRequest)`;
  `AppointmentQueryHandler` trả `AppointmentsPagedResponse` và `SlotQueryHandler` trả `SlotsPagedResponse`
  (web DTO làm payload bus); `DataNotFoundRetryableException` nằm ở `infrastructure/adapter/exception` mà
  `application` dùng; `AppointmentController` sinh `UUID.randomUUID()` — id là quyết định nghiệp vụ, chuyển
  vào application service.
- **clinical**: vùng `workflow`; `MedicalFormMapper` còn phụ thuộc DTO của controller (F77).
- **platform**: `NotificationCommandHandler` 275 dòng (fan-out query + format tiền tệ + dựng biến template)
  trong khi `application/service/notification` chỉ là registry hai class — chuyển phần dựng biến vào
  application, handler còn load → assemble → send. Kèm đổi tên `NotificationControllerImpl` (R7).
- **identity**: vùng `auth` đã xong ở bước 2.5. Còn vùng `staff`: `application/dto/CreateStaffRequest` đang
  bị bind `@Valid @RequestBody` và `StaffsPagedDTO` trả thẳng làm body — rò rỉ chiều ngược, R18 không bắt
  được, phải sửa bằng mắt.

Ràng buộc chung: **không đổi public REST path, không đổi tên field JSON**. Đây là đổi ranh giới nội bộ,
không phải đổi API.

Verify mỗi phiên: `MVN -pl <service> clean test` xanh; store R1/R18/R19 của service đó **co lại** (commit
diff store); không store nào to ra.

---

**S2.5.3 — dời package (cơ học, 0 file sửa logic).**

Dùng lại cách của bước 2: `git mv` + viết lại dòng `package` và import bằng script, script không commit vào
repo. Đích là sơ đồ ở D1.

Bắt buộc giữ: `@ProcessingGroup` trên mọi handler (TRAPS **B3/B4**), tên `@Table` (TRAPS **C9**), tên class
saga và event.

Kèm trong phiên này: đổi package đích của R6/R7/R12/R15, **xoá freeze store của R12** (sau 2.5.2 thì nó
phải xanh thật), và gom 3 out-adapter lạc chỗ — VNPay (`billing/infrastructure/adapter/payment`), S3
(`file/infrastructure/adapter/uploader`), email sender
(`notification/infrastructure/adapter/strategy/email/sender`).

Verify: `MVN clean test` cả reactor; `git diff --stat` phải gần như toàn `R`; đếm file
`find <đích> -name "*.java" | wc -l` khớp nguồn (TRAPS **E9**).

---

**S2.5.4 — một câu hỏi, một mapping.** Giữ **cả hai** query (`GetPatientByIdQuery` đòi phải có,
`GetPatientOptByIdQuery` chấp nhận vắng — hai ngữ nghĩa thật), nhưng cả hai gọi chung một hàm map đủ field.
Đổi tên `…OptById…` thành `FindPatientByIdQuery` và khai trả `Optional<PatientDto>` cho đúng sự thật.
Test bắt buộc: `phone` không null qua **cả hai** đường, và `InvoiceDetailsDto.patientPhone` có giá trị (F84).

**S2.5.5 — `@Retryable` chết.** `AppointmentQueryHandler.handle(GetAppointmentDetailsByIdQuery)` ném trong
lambda `.thenApply()` nên method proxy trả về bình thường ⇒ Spring Retry không thấy, `@Recover` là code chết
(F85). Mẫu làm đúng: `NotificationCommandHandler.requireData` (cố ý `.join()` rồi throw ra khỏi thân hàm,
Javadoc giải thích lý do). Test bắt buộc: chứng minh retry **có** chạy đủ số lần.

**S2.5.6 — `QueueItemQueryHandler`.** Tách assembler ở `application` giữ nhánh theo `QueueItemType` và luật
`PAYMENT_REQUEST` (`processingPriority = 9999` — **giữ nguyên hành vi**, chỉ đặt tên cho nó). Bỏ lời gọi
`queryGateway` sang chính `@QueryHandler` của mình (gọi thẳng repository). F88.

**S2.5.7 — identity `account` → CRUD.** 🔴 Không giao model nhỏ. Xoá `AccountAggregate`,
`AccountCreatedEvent`, `AccountProjection`, `passwordCache`; `StaffServiceImpl` gọi thẳng `AuthService` thay
vì gửi `CreateAccountCommand`; xoá `MigrateController` (password hardcode); gỡ mục tương ứng khỏi
`event-types.properties`. Lý do phải cẩn thận: đụng event catalog, xoá một aggregate, và đây là dòng R1 cuối
cùng của identity — làm xong thì **bỏ freeze R1 của identity luôn**.

### 5.3 Không thuộc 2.5

| Việc | Đẩy sang | Vì sao |
|---|---|---|
| R16a/R16b + dọn `InvoiceProjector`, `ExaminationViewProjector` | **bước 3** (cùng 3.2) | Chồng lấn việc đưa snapshot giá vào event; sửa riêng là làm hai lần (F75) |
| `BulkImportServiceImpl.pendingUploads` → saga (F86) | bước hardening riêng | Đổi mô hình, cần `SagaTestFixture` |
| Fire-and-forget command trong `@EventHandler` → `sendAndWait`/saga (F87) | bước hardening riêng | **Đổi ngữ nghĩa transaction**; `04-…#T2` đòi verify bằng spike, không được giả định |
| `SecurityExceptionHandler` trùng bậc `@Order` với handler của identity | đợt security đầy đủ | Quyết định của người dùng |

---

## 6. Phá tương thích API (đã xảy ra)

| Endpoint | Đổi gì |
|---|---|
| `POST /auth/register` | không còn nhận `role` |
| `GET /auth/me` | `role` lấy từ staff; account không staff trả `null` |
| `POST /staff` | `role` nhận thêm giá trị 3 = ADMIN |
| `POST /examination/{id}/result` | không còn đọc header `Staff-Id`; tác giả lấy từ token. **Vá lỗ giả mạo**: gateway chỉ strip `X-Auth-*`, nên client tự đặt `Staff-Id` và ký kết quả dưới tên bác sĩ bất kỳ |
| `GET /examination` | lọc theo quyền; cần token có `role` |
| `GET /examination/{id}` | trả 404 thay vì lỗi khi không thấy; 404 cả khi không có quyền (không lộ id nào tồn tại) |

---

## 7. Verify

```bash
mvn -Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full \
  -Dmaven.test.failure.ignore=true clean test
```

Trạng thái tại thời điểm viết: 5/5 `*ArchitectureTest` xanh 13/13; store R1 identity 48 → 1; chỉ còn các
failure pre-existing (4 × `*ApplicationTests.contextLoads` cần Postgres + Axon Server, và
`FormIoHtmlRendererTest.testFileRendering`).

Smoke test cần chạy trong compose trước khi squash:

- đăng nhập bằng `admin` ⇒ token có claim `role=ADMIN`;
- tạo staff role 0 (bác sĩ) và role 1 (lễ tân), đăng nhập từng người;
- lễ tân mở phiếu khám ⇒ `GET /examination` của chính họ thấy phiếu đó, của lễ tân khác **không** thấy;
- bác sĩ chưa ghi kết quả ⇒ không thấy; ghi kết quả xong ⇒ thấy;
- `GET /examination/{id}` của phiếu người khác ⇒ 404, không phải 403 (không lộ tồn tại);
- gửi request không token ⇒ 401 (không phải 400);
- platform-service vẫn gửi được mail kết quả khám ⇒ `GetExamDetailsByIdQuery` trên bus không bị phân quyền chặn.

---

## 8. Trạng thái triển khai (2026-09-22, sau đợt review)

### 8.1 Sub-step

| Sub-step | Trạng thái | Ghi chú |
|---|---|---|
| S2.5.1 | Xong | R18 nới cho contract + `platform.starter` (BasePagedResponse, Role): store R18 **rỗng** ở cả 4 service nên R18 không còn freeze |
| S2.5.2a booking | Xong | `AppointmentReadService`, `SlotReadService`, `*ViewReader` cho catalog/transaction/appointment; `SlotService` nhận `CreateSlotInput`; id lịch hẹn sinh ở application; bỏ `AppointmentsPagedResponse`/`SlotsPagedResponse`/`SlotResponse`. Vùng `patient` bị bỏ sót ở đợt đầu, đã vá ở 8.2 |
| S2.5.2b clinical | Xong | mapper lên `application`, `PackageViewReader`; request → DTO tự map ở controller |
| S2.5.2c platform | Xong | `*TemplateVariables` + `EmailTemplateVariables` ở `application/service/notification/dto`, `FormTemplateParser` là port; `EmailVariablesAssembler` dựng biến; handler còn load → assemble → render → send |
| S2.5.2d identity/staff | Xong | `*Request` (có `@Valid`) về web dto, `CreateStaffInput`/`UpdateStaffInput` cho application, `StaffViewReader`/`DepartmentViewReader` |
| S2.5.3 | Xong | layout theo D1; R6/R7/R12 đổi package, R12 hết freeze; `NotificationControllerImpl` → `NotificationController` |
| S2.5.4 | Xong | một chỗ map duy nhất, `GetPatientOptByIdQuery` → `FindPatientByIdQuery` trả `Optional` (sửa F84) |
| S2.5.5 | Xong | handler đồng bộ, ném ra khỏi thân hàm; `AppointmentQueryHandlerRetryTest` chứng minh đủ `maxAttempts` lần |
| S2.5.6 | Xong | `QueueItemResponseAssembler` giữ nhánh theo `QueueItemType` và `PAYMENT_REQUEST = 9999` |
| S2.5.7 | Đã đảo lại | `account` **quay về event sourcing** với `AccountAggregate`, xem 8.4 |

### 8.2 Đợt review (2026-09-22)

Review đối chiếu code với tài liệu này tìm ra sáu điểm; tất cả đã xử lý, cộng thêm hai quyết định kiến trúc
người dùng chốt trong cùng đợt (8.8, 8.9).

**Vùng `patient` của booking** bị bỏ sót ở S2.5.2a: `PatientController` bind thẳng `@Entity PatientView` làm
request body, và `PatientService` là class cụ thể nên **R18 không nhìn thấy gì**. Nay có `port/in`
(`PatientService` + `PatientReadService`), `CreatePatientRequest`/`PatientResponse` ở web dto, `PatientInfo` là
DTO của application, và `PatientQueryHandler` là chỗ duy nhất biết shape của contract.

**Bus round trip trong cùng một service** (D12: "trong service không đi vòng bus giữa các vùng") đã bỏ ở bốn chỗ:
`AppointmentQueryHandler` và `AppointmentProjection` gọi thẳng `PatientReadService`; `ExaminationServiceImpl`
đọc thẳng read model của chính nó qua `ExamDetailsLookup`; `QueueItemResponseAssembler` lấy phiếu khám qua
`ExamDetailsLookup` thay vì `GetExamDetailsByIdQuery`; `MedicalPackageBulkStrategy` đọc thẳng
`MedicalServiceViewRepository`. Điểm nguy hiểm nhất được gỡ: `queryGateway…join()` **bên trong** một
`@QueryHandler` là một handler của bus chặn chờ một handler khác của cùng bus.

**`adapter/external/` (D1) nay tồn tại thật** ở booking (billing, catalog), clinical (examination, workflow) và
platform. Mọi câu hỏi xuyên context đi qua một port tên theo nghiệp vụ ở `application/port/out` —
`StaffDirectory`, `PatientDirectory`, `DepartmentDirectory`, `MedicalServiceCatalog`, `AppointmentLookup`,
`InvoiceLookup`, `ExamLookup`, `DepartmentQueues` — và adapter ở `..adapter.external.<context>..` là nơi duy
nhất còn nhắc `QueryGateway` cùng query của context khác. Đây là điều kiện để **R15/R16b của bước 3** có đích
để trỏ tới. `BulkOpsStrategy.validateForeignKeys` không còn nhận `QueryGateway` làm tham số.

**`account` quay lại event sourcing**, đảo ngược D7 (xem 8.4). `passwordCache` không quay lại: `AccountAggregate`
nhận `PasswordHasher` (interface ở `domain/service`, Axon resolve qua `SpringBeanParameterResolverFactory`) và
băm **trước khi** apply event, nên event mang hash chứ không mang gì đọc được. `AccountProjector` là người ghi
duy nhất vào bảng `account`.

**Danh tính đi theo command/query** bằng một cặp Axon interceptor thay vì tách đường đọc theo transport (8.8),
và lớp `ExamViewReader` bị bỏ (8.9).

**Gateway strip `X-Auth-*` vô điều kiện.** Trước đây chỉ strip trên đường có token, nên public path, `OPTIONS`
và `security.jwt.enabled=false` đều cho header client đi thẳng xuống. Hôm nay vô hại (booking/platform chưa gắn
`GatewayAuthenticationFilter`) nhưng javadoc của `AuthHeaders` hứa vô điều kiện, và đó là thứ service sau này
sẽ tin. Hai test mới canh việc này.

**`ExaminationQueryHandler` có test canh** việc nó *không* đi qua read service có `@PreAuthorize` — điểm chết
người ở mục 5.0.2, trước đây chỉ có smoke test thủ công canh.

### 8.3 Đăng nhập bằng email

`accountName` và `staff.email` từng là hai field rời với hai unique constraint, nên `POST /staff` kiểm được
email trùng nhưng **không** kiểm được tên đăng nhập trùng: staff vào event store xong rồi mới fail ở bước tạo
account, để lại một nhân viên không đăng nhập được. Nay **email là tên đăng nhập**: một khoá duy nhất, kiểm một
lần trước khi ghi bất cứ thứ gì. `accountName` biến mất khỏi `CreateStaffRequest`, `CreateStaffInput`,
`CreateStaffCommand` và `StaffCreatedEvent`; cột `account.account_name` giữ nguyên tên (đổi tên cột với
`ddl-auto=update` để lại một cột NOT NULL mồ côi) nhưng luôn chứa email. Admin seed thành `admin@clinic.local`.

### 8.4 D7 đã đổi: `account` là aggregate

D7 kết luận `account` nên là CRUD vì "invariant duy nhất là tên đăng nhập không trùng, mà unique constraint ở DB
làm tốt hơn aggregate + query TOCTOU". Lập luận đó rơi khi **chính tên đăng nhập là aggregate identifier**: lần
tạo thứ hai cho cùng một tên đụng event đầu tiên của aggregate và bị event store từ chối, không có khe nào giữa
kiểm và ghi. Đó là invariant thật, mạnh hơn unique constraint vì nó chặn ở chỗ ghi sự thật chứ không ở chỗ chiếu.

Đánh đổi đã biết và chấp nhận: **hash nằm vĩnh viễn trong một store append-only**. Không rotate, không xoá được,
mọi hash cũ còn nguyên sau mỗi lần đổi mật khẩu. bcrypt có salt nên không phải thảm hoạ, nhưng nếu sau này có
yêu cầu xoá dữ liệu người dùng thì đây là chỗ phải xử lý trước.

Kéo theo: `POST /auth/register` trả **202** thay vì token — bảng `account` do projection ghi nên chưa tồn tại
ngay khi command xong, và người sẽ dùng tài khoản đó không phải người đang gọi.

### 8.5 R19 không có răng — đã biết, giữ nguyên

R19 cấm class có `@QueryHandler` phụ thuộc `org.springframework.data..`. Vì repository nằm ở
`application/port/out`, handler hầu như không bao giờ chạm tên gói đó: `MedicalFormQueryHandler` *import*
`Specification` mà vẫn xanh (biến cục bộ không sinh dependency trong bytecode). **"R19 xanh" không có nghĩa
handler đã mỏng** — `MedicalPackageQueryHandler` 114 dòng, `InvoiceDetailsQueryHandler` 108, `StaffQueryHandler`
87 vẫn dựng DTO tại chỗ.

Quyết định: giữ nguyên. Query handler được phép inject repository port của chính vùng mình và dùng thẳng; tách
`*ViewReader` chỉ bắt buộc khi thật sự có **hai** người đọc cùng dữ liệu theo hai cách khác nhau. Bọc một
reader chỉ để có thêm một lớp là nghi lễ — `PatientReadServiceImpl` và `ExaminationReadServiceImpl` đều từng bị
tách làm hai như vậy và đã gộp lại (8.9); chỗ dùng chung thật sự còn lại là một mapper (`ExamMapper`).

### 8.6 Phân quyền: **chưa triển khai**

Coi như phân quyền chưa có trong dự án này. Những gì bước 2.5 để lại là **chỗ đứng** cho nó, không phải nó:
`GatewayAuthenticationFilter` + `CallerContext` + `SecurityExceptionHandler` ở `platform-starter`, và đúng một
lát cắt mẫu (`ExaminationReadServiceImpl` + `ExamVisibilityPolicy`) chứng minh luật theo dòng đặt được ở đâu.

Toàn bộ bề mặt `@PreAuthorize` hôm nay là hai chỗ: `ExaminationReadServiceImpl` (`isAuthenticated()` + vị từ
dòng) và `AuthController.createAccount` (`hasRole('ADMIN')`). Ghi kết quả khám, mở phiếu khám, tạo/sửa/xoá
staff, department, catalog đều không kiểm vai.

🔴 **Nợ đã biết, để lại cho task phân quyền** (có chủ ý, không chặn merge): `POST /staff` là `permitAll()` trong
`SecurityConfig` của identity và chỉ cần *một token hợp lệ bất kỳ* ở gateway, trong khi D6 nới `role` lên 3 =
ADMIN. Nghĩa là **bất kỳ người dùng đã đăng nhập nào cũng tạo được một staff ADMIN rồi đăng nhập bằng nó.**
Trước D6 đường này chỉ đẻ ra được MANAGER. Đây là việc đầu tiên của task phân quyền.

### 8.7 Lệch tài liệu còn lại, để lại có chủ đích

- `rest/dto` chưa tách `request`/`response` như D1 gợi ý.
- Catalog, staff, department vẫn đọc qua `QueryGateway` từ controller, không qua read service — D2 chỉ **bắt
  buộc** khi có luật phân quyền theo dòng, ba nơi này chưa có luật đó.
- `ExaminationController` trả thẳng `ExamDetailsDto` (DTO của **contract**) làm body HTTP, `StaffController` trả
  `StaffsPagedDTO` (DTO của application). D8 nói hai consumer phải có hai kiểu; rò rỉ chiều ngược này R18 không
  bắt được. Đổi cùng lúc với task nào chạm tới shape của API.
- Security của identity nằm ở `auth/infrastructure/{config,security}` chứ không ở gốc service như D1 đòi, và
  identity tự parse JWT bằng `JwtAuthenticationFilter` riêng thay vì dùng `GatewayAuthenticationFilter` của
  starter — hai cơ chế xác thực trong một hệ.
- Command/event handler còn ở `application/handler` ở ba vùng (`PaymentEventHandler`, `ExamEventHandler`,
  `EmailVerificationCommandHandler`); theo D1 chúng thuộc `infrastructure/adapter/axon/…` như
  `NotificationCommandHandler` đã chuyển.
- `StaffDirectory` bị lặp ở ba vùng (booking/billing, clinical/examination, clinical/workflow). Cố ý: mỗi vùng
  khai cái nó cần, và hai adapter 15 dòng rẻ hơn một shared kernel giữa các vùng.
- Mục 6 (API break) chưa báo frontend, và sau đợt này có thêm: `POST /staff` bỏ field `accountName`,
  `POST /auth/register` trả 202 không kèm token, `POST /patient` nhận DTO thật thay vì `PatientView`,
  `GET /patient/{id}` trả 404 khi không thấy, tên đăng nhập là email.


### 8.8 Danh tính đi theo command/query (thay tiền đề của D3)

D3 dựng trên một sự thật kỹ thuật: `SecurityContextHolder` là ThreadLocal, handler của bus chạy trên thread
khác, nên `@PreAuthorize` ở đó thấy anonymous. Kết luận khi đó là "bus không mang quyền người dùng", và hệ quả
là mọi dữ liệu đọc phải tồn tại hai đường — một đường có phân quyền cho người, một đường không cho máy.

Nay tiền đề đó được gỡ: **danh tính đi cùng message dưới dạng Axon metadata**, đúng chỗ mà `SecurityContext`
không đi được.

```
REST → GatewayAuthenticationFilter → SecurityContext
     → CallerContext
     → CallerMetadataDispatchInterceptor   (stamp metadata)
     → CommandGateway / QueryGateway → Axon Server
     → CallerAuthenticationInterceptor     (dựng lại Authentication)
     → @PreAuthorize → @CommandHandler / @QueryHandler
```

**Metadata mang gì.** `auth-actor` (`user` hoặc `system`), rồi `auth-user-id`, `auth-account-id`, `auth-staff-id`,
`auth-role`. Chỉ vậy — **không truyền JWT**. Service nhận chỉ cần biết ai đang hỏi thì không có lý do cầm một
credential nó có thể phát lại; nếu về sau có consumer thật sự phải tự validate token thì đó là một cơ chế khác,
quyết định riêng. `X-Auth-Account-Id` được thêm vào gateway để `accountId` có đường đi tiếp (mang theo cho
downstream, chưa dùng để phân quyền).

**Ba trạng thái, không phải hai.** Đây là phần dễ làm sai nhất:

| `auth-actor` | Nghĩa | Ở đầu nhận |
|---|---|---|
| `user` | có người thật đứng sau | `Authentication` với principal `AuthenticatedUser` + `ROLE_<role>` |
| `system` | scheduler, saga, event handler, service tự gọi | principal `SystemCaller` + `ROLE_SYSTEM` |
| *vắng* | người gửi không stamp gì cả | để nguyên anonymous ⇒ handler có `@PreAuthorize` **từ chối** |

Vắng metadata **không** được coi là system: nếu coi vậy thì một người gửi quên interceptor lại thành người gửi
có toàn quyền. Vì thế `CallerMetadataDispatchInterceptor` luôn stamp, kể cả `system`, và booking/platform —
không có Spring Security trên classpath — vẫn đăng ký nó qua `NoCallerContext`, nếu không mọi message của chúng
sẽ bị từ chối ở identity/clinical.

**Chỉ command và query, không event.** Event mô tả việc đã xảy ra và được replay nhiều năm sau cho bất kỳ ai
đang lắng nghe; phân quyền event handler theo danh tính của người từng gây ra nó sẽ làm replay chạy khác lần
đầu. Interceptor không đăng ký trên event processor, và `CorrelationDataProvider` mặc định của Axon không copy
các key này sang event, nên không có gì rò vào event store.

**`isSystem()` trên `CallerContext`.** Một luật thu hẹp theo người không có ai để thu hẹp khi người gọi là máy,
và phải nói ra điều đó chứ không rơi vào nhánh "không có danh tính ⇒ không thấy gì". `ExamVisibilityPolicy` mở
toàn bộ cho system caller — quyền của nó đến từ việc nó cầm được message trên bus nội bộ.

### 8.9 Bỏ lớp `ExamViewReader`

Kéo theo 8.8 và theo yêu cầu review: không còn reader riêng lồng trong service. `ExamViewReader` bị xoá; phần
paging/specification về thẳng `ExaminationReadServiceImpl`, phần map vẫn ở `ExamMapper` (đã tồn tại từ trước)
nên mapping vẫn chỉ có một bản.

Nhưng **hai port đọc thì vẫn còn hai**, và lý do đã đổi — không còn là "transport khác nhau" mà là **câu hỏi
khác nhau**:

- `ExaminationReadService` — *duyệt*: "những phiếu khám tôi được xem". Quyền đến từ **cột trên dòng** (bác sĩ đã
  ghi kết quả, lễ tân đã mở phiếu). Có `@PreAuthorize` + vị từ dòng. Giờ handler trên bus cũng gọi được vì
  danh tính đã tới nơi.
- `ExamDetailsLookup` — *lấy theo id*: "phiếu khám gắn với việc tôi đang cầm". Quyền đến từ việc đã cầm được
  cái trỏ tới nó: một queue item vừa giao cho bác sĩ này, một command bảo platform gửi kết quả.

🔴 Gộp hai cái làm một là một lỗi im lặng, không phải chuyện gọn hơn: lọc theo tác giả sẽ **giấu queue item của
chính bác sĩ khỏi họ cho tới khi họ ghi xong kết quả** (chưa ghi thì chưa phải tác giả), và platform sẽ ngừng
gửi mail kết quả khám. Không unit test nào của đường duyệt bắt được. `ExaminationQueryHandlerTest` canh đúng
chỗ đó.

### 8.10 Verify

`MVN -Dmaven.test.failure.ignore=true clean test` cả reactor: 4 × `*ArchitectureTest` xanh 16/16, không rule nào
còn freeze ngoài R2 của identity (`DayOff` là `@Embeddable` trong `domain`). Store mồ côi của R1 ở
booking/platform/identity đã xoá — chúng còn ghi những vi phạm đã sửa từ lâu và làm người đọc tưởng code còn hỏng.

Failure còn lại đúng bằng baseline: 4 × `*ApplicationTests.contextLoads` (cần Postgres + Axon Server) và
`FormIoHtmlRendererTest.testFileRendering`.

Chưa kiểm được: smoke test trong compose (mục 7).
