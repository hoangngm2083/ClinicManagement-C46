# Bước 2 — ArchUnit + template hexagonal chuẩn

Nhánh: `refactor/step2-hexagonal`
Điều kiện: bước 1 đã merge, build xanh, compose dev chạy được.
Đọc trước: `TRAPS.md` mục **B3, B4, E2, E6**.

Mục tiêu: **một layout duy nhất cho 4 service**, có port thật, và ArchUnit giữ nó không trôi.
Không đổi hành vi, không đổi API.

> ⚠️ **Layout đích ở mục dưới đã bị `05-step2.5-layout-read-side-authorization.md` thay thế** (adapter chia
> theo công nghệ, bỏ `in`/`out`, read side phân tầng). Phần còn lại của tài liệu này — bẫy processing group,
> S2.1 đến S2.4, bảng rule R1–R12 — vẫn là lịch sử đúng của bước 2.

---

## Layout chuẩn (đích)

```
com.clinic.c46.<context>[.<module>]
├── domain/                     # KHÔNG import jakarta.persistence, KHÔNG spring-web, KHÔNG adapter
│   ├── aggregate/              # @Aggregate (Axon annotation được phép)
│   ├── command/                # command nội bộ của context
│   ├── event/                  # event nội bộ (event công bố nằm ở <x>-contract)
│   ├── valueObject/ enums/ exception/
│   └── service/                # domain service thuần
├── application/
│   ├── port/in/                # use case interface: BookAppointmentUseCase…
│   ├── port/out/               # PatientLookupPort, NotificationPort, SlotRepositoryPort…
│   ├── service/                # implement port/in, chỉ phụ thuộc port/out + domain
│   ├── handler/query/          # @QueryHandler
│   ├── saga/  scheduler/  dto/
└── infrastructure/
    ├── adapter/in/web/{controller,dto}      # REST
    ├── adapter/in/ws/                       # WebSocket (clinical)
    ├── adapter/out/axon/                    # implement port/out bằng Command/QueryGateway
    ├── adapter/out/persistence/             # implement port/out bằng JPA
    ├── persistence/{projection,projector}   # @Entity read model + @EventHandler (Spring Data repositories: application/port/out, F78)
    └── config/
```

Khác biệt so với hiện trạng: `@Entity` rời khỏi `domain/view` sang `infrastructure/persistence/projection`;
Spring Data repository chuyển từ `application/repository` sang `application/port/out` (là interface application sở hữu,
Spring chỉ cấp implementation, FINDINGS F78) và R1 cho phép application đọc `persistence/projection`.
`CommandGateway`/`QueryGateway`/`EventGateway` được dùng thẳng ở `application` và `infrastructure` (chỉ cấm ở `domain`, R9); port chỉ tạo khi tên nó nói lên ý nghĩa nghiệp vụ, không tạo chỉ để bọc
gateway (FINDINGS F70).

---

## 🔴 Bẫy lớn nhất của bước này: đổi package = đổi processing group

Axon 4: nếu handler **không** có `@ProcessingGroup`, tên processing group mặc định là **tên package** của class
handler. Trong repo hiện chỉ `EmailVerificationProcessingSaga` có `@ProcessingGroup`.

Hệ quả: di chuyển `AppointmentProjection` từ `application.listener` sang `infrastructure.persistence.projector`
⇒ group mới ⇒ **token mới ⇒ replay lại từ đầu**, và hàng `token_entry` cũ trở thành rác.

**Bắt buộc làm trước khi di chuyển bất kỳ handler nào:**

1. Xem tên group thật đang dùng:

```bash
docker compose exec postgres psql -U booking -d booking_db -c "SELECT processor_name, segment FROM token_entry;"
```

2. Với **mọi** class có `@EventHandler`/`@SagaEventHandler`, thêm `@ProcessingGroup("<tên ổn định>")`
   **trong một checkpoint riêng, trước khi di chuyển file**, đặt đúng bằng tên group hiện tại (tên package cũ)
   → token được giữ nguyên khi class đổi package.
3. Sau khi di chuyển xong và hệ thống chạy ổn, mới đổi tên group sang tên đẹp (`booking-projections`,
   `clinical-queue-projections`…) — và chấp nhận một lần replay có kiểm soát.
4. Nếu chấp nhận replay: xác nhận projection **idempotent** (dùng `save()` theo id, không `+=`, không gửi mail).

---

## S2.1 — Module `platform-archunit`

Module mới `platform-archunit/` (`com.clinic.c46.platform.archunit`), dependency:
`com.tngtech.archunit:archunit-junit5` (scope compile ở module này, test ở service).

Cung cấp `HexagonalRules` với các rule nhận tham số `basePackage`:

| # | Rule | Nội dung |
|---|---|---|
| R1 | `layerDependencies` | `layeredArchitecture()`: domain ← application ← infrastructure. Domain không được biết hai tầng kia. |
| R2 | `domainIsPersistenceFree` | class trong `..domain..` không import `jakarta.persistence..`, `org.springframework.data..`, `org.hibernate..` |
| R3 | `domainIsWebFree` | `..domain..` không import `org.springframework.web..`, `jakarta.servlet..` |
| R4 | `applicationIsWebFree` | `..application..` không import `org.springframework.web..` |
| R5 | `springDataRepositoriesArePorts` | class kế thừa `org.springframework.data.repository.Repository` chỉ nằm trong `..application.port.out..` (F78) |
| R6 | `entitiesLiveInInfrastructure` | class có `@Entity` chỉ nằm trong `..infrastructure.persistence..` |
| R7 | `controllersLiveInWebAdapter` | `@RestController` chỉ trong `..infrastructure.adapter.in.web..`, tên kết thúc `Controller` |
| R8 | `noCrossContextDependency` | `com.clinic.c46.<a>..` không phụ thuộc `com.clinic.c46.<b>..` trừ `com.clinic.c46.<b>.contract..` |
| R9 | `gatewaysNotInDomain` | `..domain..` không phụ thuộc `CommandGateway`/`QueryGateway`/`EventGateway`/`CommandBus`/`QueryBus`/`EventBus`; annotation Axon của aggregate và `AggregateLifecycle` vẫn được phép. Các tầng khác dùng gateway thẳng (F70) |
| R10 | `noFieldInjection` | `@Autowired` trên field bị cấm, **trừ** `..saga..` (Axon yêu cầu field transient) |
| R11 | `noTransactionalInDomain` | `@Transactional` không xuất hiện trong `..domain..` |
| R12 | `namingConventions` | `*Aggregate` trong `..domain.aggregate..`, `*Command`/`*Event` là record hoặc final, `*QueryHandler` trong `..application.handler.query..` |

Mỗi service thêm một test:

```java
@AnalyzeClasses(packages = "com.clinic.c46.booking",
                importOptions = ImportOption.DoNotIncludeTests.class)
class BookingArchitectureTest {
    @ArchTest static final ArchRules hex = ArchRules.in(HexagonalRules.class);
}
```

**Chiến lược áp dụng: `FreezingArchRule`.**
Bọc rule R1–R7 bằng `FreezingArchRule.freeze(...)`, store ở
`<service>/src/test/resources/archunit_store/` và **đưa store vào git**. Build xanh ngay từ đầu; mọi vi phạm
*mới* bị chặn, vi phạm cũ được gỡ dần. R8–R11 **không freeze** (phải xanh ngay).

**Verify:** `mvn ... test` xanh trên cả 4 service; cố tình thêm một import sai trong domain → test đỏ.

---

## S2.2 — Template: chuẩn hoá `booking-service` (2 checkpoint)

Làm mẫu đầy đủ trên service này trước, các service khác copy y hệt.

### Checkpoint 1 — ghim processing group

Thêm `@ProcessingGroup` cho mọi handler của **cả bốn vùng**: `AppointmentProjection`, `BookingStatusProjection`,
`MedicalPackageRepProjection` (replica, đã đổi tên ở S1.3c), `ServiceProjection`, `SlotProjection`,
`BookingProcessingSaga`, `CancelAppointmentProcessingSaga`, cộng projection của patient / package owner / payment
(giá trị = tên package hiện tại, xem mục bẫy ở trên). Không di chuyển file trong checkpoint này.

**Verify:** khởi động service, `SELECT processor_name FROM token_entry;` **không sinh thêm hàng mới**.

### Checkpoint 2 — hexagonal layout + ports

1. `git mv domain/view/*` → `infrastructure/persistence/projection/` (giữ nguyên `@Table`, xem TRAPS **C9**).
2. `git mv application/repository/*` → `application/port/out/` (F78; không đưa repository vào `infrastructure`).
3. `git mv application/listener/*` → `infrastructure/persistence/projector/`.
4. Port ở `application/port/out` chỉ khi tên nó mang ý nghĩa nghiệp vụ (ví dụ `PatientLookupPort`); **không** tạo
   port chỉ để bọc `QueryGateway`/`CommandGateway` (F70). Các port cho biên xuyên context làm ở bước 3 (3.6).
5. `BookingServiceImpl` (→ đổi tên `AppointmentApplicationService` nếu muốn) được giữ `CommandGateway`/`QueryGateway`.
6. 🔴 `deleteAppointment()` đang gọi thẳng `appointmentViewRepository.deleteById()` — ghi trực tiếp vào read
   model, sai CQRS và sẽ "sống lại" khi replay. Đổi thành command → aggregate → event → projection xoá.
   Đây là **thay đổi hành vi duy nhất được phép** ở bước 2; phải có test đi kèm.
7. Cập nhật test đã có (`SlotProjectionTest`, `SlotAggregateTest`, `SlotViewTest`, `BookingProcessingSagaTest`,
   các retry test) — chỉ sửa import/package.

**Verify:** `mvn ... -pl booking-service -am test`; chạy compose dev, smoke test luồng booking đầy đủ
(mục `01-…#S1.8` số 4).

---

## S2.3 — Áp template cho 3 service còn lại (mỗi service 1–2 checkpoint)

Thứ tự đề xuất (dễ → khó): `platform` → `identity` → `clinical`.

Với mỗi service, lặp đúng 2 checkpoint như S2.2 (processing group trước, di chuyển sau).
Cả ba đều là service gộp nên có 2–4 vùng package con — làm **từng vùng một**, không làm cả service trong
một lượt. `booking-service` (4 vùng) đã làm ở S2.2, cũng theo từng vùng.

Sau mỗi service: gỡ dần `FreezingArchRule` store của service đó (xoá file store → rule phải xanh thật).

---

## S2.4 — Chốt

- Cập nhật `CLAUDE.md`: thay mô tả layout cũ (`application/repository (ports)`, `domain/view`) bằng layout
  chuẩn ở đầu file này; ghi rõ ArchUnit là cổng kiểm tra và freeze store nằm ở đâu.
- Xoá mọi `archunit_store` đã trống.
- Ghi vào `FINDINGS.md` những vi phạm cố tình giữ lại kèm lý do.

**Definition of Done:** 4 service đều có ArchitectureTest xanh; `grep -rn "@Entity" --include=*.java <service>/src/main/java/**/domain` rỗng;
`grep -rn "CommandGateway\|QueryGateway" <service>/src/main/java/**/domain` rỗng.

---

## Commit của bước 2

Sau khi S2.4 xanh, squash toàn bộ checkpoint `wip:` thành **một** commit (TRAPS **E1**):

```
refactor: hexagonal layout enforced by ArchUnit

- platform-archunit: R1-R12, FreezingArchRule cho R1-R7
- @Entity + Spring Data repository rời khỏi domain/application sang infrastructure
- domain không phụ thuộc gateway/bus của Axon (R9); port chỉ có khi mang ý nghĩa nghiệp vụ
- @ProcessingGroup tường minh cho mọi handler (token giữ nguyên khi đổi package)
- deleteAppointment() đi qua command -> aggregate -> event thay vì xoá thẳng read model
```
