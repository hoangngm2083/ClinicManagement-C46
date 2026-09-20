# Bước 1 — Bounded context + CommonService + Docker

Nhánh: `refactor/step1-boundaries`
Đọc trước: `00-overview.md`, `TRAPS.md` (toàn bộ mục A, B, C, D).

Bước này **không sửa logic nghiệp vụ**. Chỉ: gom module, đổi package, tách thư viện, dựng lại Docker.
Nếu bạn thấy mình đang viết `if`/`for` mới, bạn đã đi sai hướng.

Thứ tự sub-step là bắt buộc. Mỗi sub-step: **build xanh → checkpoint `wip:` → sang sub-step sau**.
Cả bước 1 gộp lại thành **một commit** khi merge (TRAPS **E1**) — message ở cuối file này.

---

## S1.0 — Baseline & dọn rác

1. `git checkout -b refactor/step1-boundaries`
2. Chạy và lưu baseline:

```bash
mvn -Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full -pl CommonService install
mvn -Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full -Dmaven.test.failure.ignore=true test > docs/refactor/baseline-tests.txt 2>&1
```

`-Dmaven.test.failure.ignore=true` là bắt buộc: không có nó, build dừng ở `CommonServiceApplicationTests`
đỏ sẵn và 11 module còn lại bị SKIPPED ⇒ baseline vô dụng. Dùng **đúng cờ này** mỗi lần so sánh về sau.

3. **Không có bước audit/backup event store.** Dev lẫn EC2 đều đã xoá sạch dữ liệu (D1, xác nhận 2026-09-21)
   nên không cần backup, không cần `event-inventory.txt`, không cần fixture. Một lệnh kiểm tra cho chắc:

```bash
docker volume ls | grep -E "axon-(events|data)|pgdata"    # phải rỗng
```

   Nếu lệnh này **ra kết quả** ⇒ có ai đó đã restore dữ liệu: dừng, D1 phải quay lại phương án upcaster ở
   `migrate_axon_event.md`.
4. Xoá thư mục Eclipse rác (không được git track): `ApiGateway/bin`, `AuthService/bin`, `BookingService/bin`,
   `CommonService/bin`, `ExaminationFlowService/bin`. Thêm `bin/` vào `.gitignore`.
5. Tạo `docs/refactor/FINDINGS.md` (nơi ghi những thứ phát hiện nhưng **không** sửa trong bước này).

**Verify:** `git status` sạch ngoài các file kế hoạch; `baseline-tests.txt` có nội dung; không có volume dữ liệu.

---

## S1.1 — Parent pom chuẩn

**Mục tiêu:** hết version drift (D7). Chưa đụng source.

1. Đổi `pom.xml` gốc thành parent thật:
   - `artifactId` giữ `c46-system`, thêm `<parent>` là `spring-boot-starter-parent:3.5.7`.
   - `<properties>`: `java.version=21`, `axon.version=4.11.2`, `spring-cloud.version` (cho gateway),
     `lombok.version` **không** hardcode (để flag CLI override được).
   - `<dependencyManagement>`: pin `axon-spring-boot-starter`, `springdoc`, `guava`, `jjwt`, `flyway`,
     `opencsv`, `commons-text` — mọi version đang rải rác trong module con.
2. Mỗi module con: `<parent>` trỏ về `c46-system` (`<relativePath>../pom.xml</relativePath>`), **xoá**
   `<version>` của dependency đã được quản lý ở parent, xoá `<java.version>` cục bộ.
3. Module đang ở Boot 3.2.0 (`CommonService`, `MedicalPackageService`, `StaffService`, `FileService`),
   gateway ở 3.4.1, và Axon 4.10.0 (`CommonService`, `MedicalPackageService`) sẽ nhảy lên 3.5.7 / 4.11.2 →
   xem TRAPS **C10, C11**. Nếu có lỗi biên dịch/khởi động, sửa **ngay trong sub-step này**, đừng để lẫn vào
   bước sau.

**Verify:**

```bash
mvn -Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full clean install -DskipTests
mvn -Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full test
```

Kết quả test phải **giống** `baseline-tests.txt` (cùng số test, cùng danh sách fail).

**STOP nếu:** có test mới fail → tìm nguyên nhân version, không đi tiếp.

---

## S1.2 — Tách CommonService thành platform-starter + 4 contract

Đây là sub-step nặng nhất. Chia làm 4 checkpoint.

### S1.2a — Tạo module rỗng

Tạo 5 thư mục module ở root, mỗi cái có `pom.xml` (parent = `c46-system`) và thêm vào `<modules>`:

```
platform-starter/            com.clinic.c46.platform.starter
identity-contract/           com.clinic.c46.identity.contract
booking-contract/            com.clinic.c46.booking.contract
clinical-contract/           com.clinic.c46.clinical.contract
platform-contract/           com.clinic.c46.platform.contract
```

Dependency cho **contract** (tối thiểu, không Spring, không JPA):
`org.axonframework:axon-messaging` (cho `@TargetAggregateIdentifier`), `com.fasterxml.jackson.core:jackson-annotations`,
`lombok` (provided), `jakarta.validation-api` (vì command/query đang dùng bean validation).

Dependency cho **platform-starter**: `spring-boot-starter`, `spring-boot-starter-cache`, `caffeine`,
`spring-boot-starter-validation`, `spring-data-jpa`, `jakarta.persistence-api`, `spring-web`, `spring-retry`,
`spring-aspects`, `axon-spring-boot-starter`, `jjwt-*`, `jackson-databind`.

**Verify:** `mvn ... -DskipTests install` xanh (module rỗng vẫn build được).

### S1.2b — Chuyển phần kỹ thuật sang platform-starter

| Nguồn (`CommonService/.../CommonService/`) | Đích (`platform-starter/.../platform/starter/`) |
|---|---|
| `config/CommonAxonConfig`, `AxonValidationConfig`, `CommonRetryConfig`, `CommonSpringCacheConfig`, `DeadlineManagerConfig`, `EventProcessorErrorHandlingConfig` | `config/` |
| `config/CommonServiceConfig` | **XOÁ** — thay bằng auto-configuration (dưới) |
| `exception/*` (5 file) | `exception/` |
| `helper/*` (5 file) | `helper/` |
| `query/BaseQueryHandler` | `query/` |
| `domain/BaseView` | `persistence/BaseView` |
| `converter/JsonNodeConverter` | `persistence/JsonNodeConverter` |
| `dto/BasePagedResponse`, `dto/PagingAndSortingRequest` | `web/` |
| `security/JwtTokenVerifier` | `security/` |
| `src/main/resources/application-common.properties` | `src/main/resources/` (giữ nguyên tên file) |
| `src/main/resources/db/migration/V2__create_axon_token_entry.sql` | `src/main/resources/db/migration/` |
| `converter/PriceMapConverter` | **XOÁ** (không nơi nào dùng) — ghi vào FINDINGS |
| `exception/MissingServiceByIdException` | **XOÁ** nếu không nơi nào dùng — kiểm tra trước, ghi FINDINGS |
| `type/Shift` | **Sao chép 2 bản**: `booking-service/.../booking/domain/Shift` và `identity-service/.../identity/domain/Shift` (xem S1.3). Tạm thời để ở `platform-starter/type/Shift`, gỡ ở S1.3. |

🔴 `CommonAxonConfig` chứa serializer (`defaultTyping()`) — **không đổi hành vi serializer ở sub-step này**.
Mọi thay đổi serializer thuộc S1.5.

Thay `@ComponentScan("com.clinic.c46.CommonService")` bằng auto-configuration:

1. Tạo `platform-starter/src/main/java/.../starter/PlatformAutoConfiguration.java`:
   `@AutoConfiguration` + `@Import({CommonAxonConfig.class, AxonValidationConfig.class, CommonRetryConfig.class,
   CommonSpringCacheConfig.class, DeadlineManagerConfig.class, EventProcessorErrorHandlingConfig.class,
   BaseGlobalExceptionHandler.class})`.
2. Khai báo trong
   `platform-starter/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
   (một dòng: FQN của `PlatformAutoConfiguration`).
3. Ở mỗi service, xoá `@Import({BaseGlobalExceptionHandler.class, CommonAxonConfig.class, CommonServiceConfig.class, ...})`
   trên class `*Application`.
4. Viết test bảo vệ (TRAPS **C5**) đặt ở `platform-starter/src/test/.../PlatformStarterPropertiesTest`:
   `@SpringBootTest` assert `axon.axonserver.servers`, `spring.jpa.hibernate.ddl-auto=update`,
   `spring.datasource.hikari.maximum-pool-size=20`, `axon.deadline.persistent=true`.
   Thống nhất **một** cách nạp file (`@PropertySource` ở `CommonAxonConfig` hay `spring.config.import` như
   `PatientService` đang dùng), không để song song hai kiểu.

**Verify:** `mvn ... clean install -DskipTests` + `mvn ... test`; so với baseline. Khởi động **một** service
bằng `docker compose up postgres axon-server booking-service` (Axon volume rỗng) và kiểm tra log không có
`Axon Server connection ... localhost` (dấu hiệu mất `application-common.properties`).

### S1.2c — Chuyển contract

Bảng ánh xạ đầy đủ. Package đích = `com.clinic.c46.<context>.contract.<nhóm>`.

**identity-contract** (Auth + Staff + Department)

| Nguồn | Đích |
|---|---|
| `event/auth/EmailVerifiedEvent`, `EmailVerificationFailedEvent` | `event/` |
| `event/staff/DoctorCreatedEvent`, `DoctorUpdatedEvent`, `DoctorDeletedEvent`, `DepartmentCreatedEvent`, `DepartmentUpdatedEvent`, `DepartmentDeletedEvent` | `event/` |
| `query/staff/*` (3), `query/department/*` (2) | `query/` |
| `command/auth/VerifyEmailCommand` | `command/` + `// TODO(step3)` (booking → identity) |
| `command/auth/CreateAccountCommand` | **nội bộ identity** sau S1.3b → chuyển thẳng vào `identity-service`, không vào contract |

**booking-contract** (Patient + Booking + Medical-Package + Payment)

| Nguồn | Đích |
|---|---|
| `event/patient/PatientCreatedEvent` | `event/` |
| `command/patient/PatientCreationFailedEvent` | `event/` (đang nằm nhầm trong package `command`) |
| `event/medicalPackage/*` (7) | `event/` |
| `event/payment/InvoiceCreatedEvent`, `TransactionCompletedEvent` | `event/` |
| `query/patient/*` (4), `query/appointment/*` (2), `query/medicalPackage/*` (9), `query/invoice/GetInvoiceDetailsByIdQuery` | `query/` |
| `dto/PatientDto`, `AppointmentDetailsDto`, `MedicalPackageDTO`, `MedicalPackageRepDto`, `InvoiceDetailsDto`, `domain/MedicalPackagePrice` | `dto/` |
| `command/payment/CreateInvoiceCommand` | `command/` + `// TODO(step3)` (clinical → booking) |
| `command/patient/CreatePatientCommand`, `DeletePatientCommand` | **nội bộ booking** sau S1.3c → chuyển thẳng vào `booking-service`, không vào contract |

**clinical-contract**: `event/examination/*` (4) → `event/`; `query/examination/*` (1),
`query/examinationFlow/*` (3) → `query/`; `dto/ExamDetailsDto`, `ExaminationDto`, `MedicalFormDto`,
`MedicalResultDto` → `dto/`; `command/examination/*` (3) → **nội bộ clinical** sau S1.3a, chuyển thẳng vào
`clinical-service`, không vào contract.

**platform-contract**: `event/file/CsvFileUploadedEvent` → `event/`;
`command/file/UploadCsvFileCommand`, `command/notification/*` (5) → `command/` + `// TODO(step3)`.

Sau đó sửa import ở 11 service (khoảng 330 dòng import). Dùng sed có lọc (TRAPS **A1**), kiểm tra lại bằng:

```bash
grep -rn "com.clinic.c46.CommonService" --include=*.java . | grep -v /target/ | grep -v /bin/
```

phải trả về rỗng.

**Verify:** `mvn ... clean install -DskipTests` + `mvn ... test` = baseline.

### S1.2d — Xoá module CommonService

Xoá thư mục `CommonService/`, gỡ khỏi `<modules>`, gỡ dependency khỏi 11 pom và thay bằng
`platform-starter` + đúng những contract mà service đó thật sự dùng.

**Ghi lại bảng "service X dùng contract nào"** vào `docs/refactor/FINDINGS.md` — bước 2 sẽ biến bảng này
thành luật ArchUnit.

**Verify:** `grep -rn "CommonService" --include=pom.xml .` rỗng; build + test xanh.

---

## S1.3 — Gộp service

Mỗi merge một checkpoint. Công thức chung cho **mỗi** merge:

1. `git mv` cây source sang module mới, đổi package bằng sed (lọc `target`/`bin`).
2. Gộp `pom.xml`: union dependency, bỏ trùng.
3. Gộp `application.properties`: chọn port theo TRAPS **C6**, union các key, **không** bỏ key nào
   (đặc biệt Quartz, Redis, mail, VNPay, JWT).
4. Xử lý va chạm class/bean/table/path theo TRAPS **C1–C4**.
5. `git mv` test tương ứng, sửa package.
6. Build + test.

### S1.3a — clinical-service = ExaminationService + ExaminationFlowService

- Package: `com.clinic.c46.clinical.examination.*` và `com.clinic.c46.clinical.workflow.*`
  (giữ hai vùng riêng, không trộn).
- 🔴 Va chạm: `ServiceRepView` / `ServiceRepViewProjector` / `ServiceRepViewRepository` — giữ bản
  **ExaminationFlow** (superset), xoá bản Examination, trỏ `ExaminationViewProjector` và query handler sang bản giữ lại.
- `CreateExaminationCommand`, `CompleteExaminationCommand`, `AddResultCommand` giờ là **nội bộ** →
  đặt ở `clinical-service/.../clinical/examination/domain/command/`.
  `clinical-contract` chỉ còn event + query + dto.
- Port 9093; giữ cả `/examination/**` và `/medical-form/**` và WebSocket `/ws/exam-workflow/**`.
- Cả hai đều có config Redis/WS? Chỉ ExamFlow có — giữ nguyên.

### S1.3b — identity-service = AuthService + StaffService

- Package: `com.clinic.c46.identity.auth.*`, `.staff.*` (Department nằm trong `.staff.*`, D3).
- 🔴 `AuthService.MigrateController` và `StaffService.MigrationController` cùng map `/migrate` ⇒
  `Ambiguous mapping` (TRAPS **C3**). Gộp thành một `IdentityMigrationController` với sub-path
  `/migrate/accounts`, `/migrate/staff`. (Tên class **không** trùng nhau, nên đây không phải lỗi bean.)
- 🔴 Hai `@RestControllerAdvice`: giữ `GlobalExceptionHandler` của Auth (kế thừa `BaseGlobalExceptionHandler`),
  bỏ `@Import(BaseGlobalExceptionHandler.class)` để không đăng ký hai lần.
- `CreateAccountCommand` (Staff → Auth) giờ **nội bộ** → đặt ở
  `identity-service/.../identity/auth/domain/command/`.
- Port 8081. Giữ `/auth/**`, `/auth/otp/**`, `/staff/**`, `/department/**`.
- `type/Shift`: tạo bản `identity/domain/Shift` dùng cho `DayOff`; gỡ `platform-starter/type/Shift` sau S1.3c.
- Quartz: Auth có saga verify email → `identity_db` phải có schema QRTZ (TRAPS **B6**).

### S1.3c — booking-service = PatientService + BookingService + MedicalPackageService + PaymentService

Merge lớn nhất. Cân nhắc chia 2 checkpoint: (Patient + Booking) rồi (Package + Payment).

- Package: `com.clinic.c46.booking.patient.*`, `.appointment.*`, `.catalog.*`, `.billing.*`
  (bốn vùng riêng, không trộn class).
- 🔴 Va chạm `MedicalPackageProjection` / `MedicalPackageView` / `MedicalPackageViewRepository`:
  `BookingService` giữ **replica** (`medical_package_rep`), `MedicalPackageService` là **owner**
  (`medical_package`), khác cột. Giữ cả hai nhưng **đổi tên bản replica** →
  `MedicalPackageRepView` / `MedicalPackageRepProjection` / `MedicalPackageRepViewRepository`,
  giữ nguyên `@Table`. Không hợp nhất dữ liệu ở bước này (TRAPS **C1b**).
- `ServiceRepView` của Booking (`service_rep`) nằm cạnh `MedicalServiceView` của Package (`medical_service`) —
  khác tên, khác bảng, không va chạm; giữ nguyên.
- `MedicalPackageRep` của Payment là `@Embeddable`, không phải entity — không va chạm.
- `MigrationController` (Patient, `/migration`) và `MigrateController` (Package, `/migrate`) **không** đụng nhau;
  gộp lại là tuỳ chọn dọn dẹp, không bắt buộc.
- `CreatePatientCommand` / `DeletePatientCommand` giờ **nội bộ** (`BookingProcessingSaga` và `PatientAggregate`
  cùng service) → đặt ở `booking-service/.../booking/patient/domain/command/`. Đây là lý do bước 3 rút còn 5 mục.
- Port 8086 (TRAPS **C6**). Giữ `/patient/**`, `/booking/**`, `/slot/**`, `/appointments/**`,
  `/medical-package/**`, `/medical-service/**`, `/payment/**`.
- Union biến môi trường: `VNP_*` + `JWT_SECRET` + Redis + Quartz. `booking_db` phải có schema QRTZ.
- `type/Shift`: bản `booking/domain/Shift` cho `SlotAggregate`.

### S1.3d — platform-service = NotificationService + FileService

- Package: `com.clinic.c46.platform.notification.*`, `com.clinic.c46.platform.file.*`.
- Port 8084. Giữ `/notifications/**` và `/files/**`.
- Union biến môi trường: `MAIL_*` + `AWS_*` + `PUBLIC_BASE_URL` (TRAPS **D12**).
- `axon.deadline.enabled=false` của Notification: giữ, kiểm tra không xung đột với File.

### S1.3e — Đổi tên gateway

- `ApiGateway` → `api-gateway`, package `com.clinic.c46.gateway`.
- `spring.application.name` đổi theo tên module mới (ảnh hưởng `axon.axonserver.client-id` và
  `hikari.pool-name` — chấp nhận).

**Verify cho cả S1.3:**

```bash
mvn ... clean install -DskipTests
mvn ... test
```

và **khởi động thật** từng service gộp bằng compose (postgres + axon-server **volume rỗng** + service đó),
đọc log tìm `ConflictingBeanDefinitionException`, `Ambiguous mapping`, `Duplicate entity`, `QRTZ`.


---

## S1.4 — Gateway & routing

Cập nhật **cả 3** file properties (TRAPS **C7**), giữ nguyên `predicates` (D2), chỉ đổi `uri`:

| Path (giữ nguyên) | uri mới |
|---|---|
| `/api/auth/**` | `http://identity-service:8081` |
| `/api/staff/**`, `/api/department/**` | `http://identity-service:8081` |
| `/api/patient/**` | `http://booking-service:8086` |
| `/api/booking/**`, `/api/slot/**`, `/api/appointments/**` | `http://booking-service:8086` |
| `/api/medical-package/**`, `/api/medical-service/**` | `http://booking-service:8086` |
| `/api/payment/**` | `http://booking-service:8086` |
| `/api/medical-form/**`, `/api/examination/**`, `/ws/exam-workflow/**` | `http://clinical-service:9093` |
| `/api/notification/**`, `/api/files/**` | `http://platform-service:8084` |
| `/api/ai/**` | `http://ai-service:8000` (không đổi) |

- Đánh lại chỉ số `routes[n]` liên tục, gộp các path cùng đích vào một route.
  Hiện `application.properties` có `routes[0..10]` còn `application-docker.properties` có `routes[0..11]`
  và `routes[10]` nằm chen giữa `[6]` và `[7]` — ba file phải khớp nhau sau sub-step này.
- Giữ nguyên `security.public-paths` (TRAPS **C8**).
- Giữ `StripPrefix=1` như cũ.
- `JwtAuthenticationFilterTest` phải vẫn xanh.

---

## S1.5 — Chốt event contract (stable type, bỏ `@class`)

Store rỗng (D1) nên sub-step này **không** phải migration — không upcaster, không backup, không deploy nhiều
pha. Nó chỉ tranh thủ cửa sổ duy nhất còn mở: đổi cách serialize event **trước khi** có event thật nào được
ghi ra. Làm sau bước 1 thì mỗi thay đổi ở đây đều kéo theo một upcaster.

Theo `migrate_axon_event.md` mục 2–4 (mục 1, 5, 6, 8 không áp dụng).

1. **Event type ổn định thay cho FQN.** Đích: `payloadType` trong store là `medical-package-created-v1`,
   không phải `com.clinic.c46.booking.contract.event.MedicalPackageCreatedEvent`. Nhờ vậy lần đổi package
   sau (rất có thể ở bước 2) không phá event store.
   Axon 4 lấy tên type từ `Class.getName()`, nên cần một `Serializer` tự ánh xạ hai chiều
   `type string ⇄ class`. Đặt ở `platform-starter/.../starter/config/`, bảng ánh xạ khai báo tường minh —
   **không** tự sinh từ tên class, vì tự sinh thì đổi tên class lại đổi type.

2. **Bỏ `JacksonSerializer.defaultTyping()`** trong `CommonAxonConfig`. Lý do nó được bật là để giữ kiểu
   generic của phần tử `List`; rà lại contract hiện tại thì không có chỗ nào cần:
   - collection duy nhất trong event là `Set<String>` (`MedicalPackageCreatedEvent`, `MedicalPackageInfoUpdatedEvent`)
   - field không nguyên thuỷ duy nhất là `JsonNode` (`ResultAddedEvent`, `MedicalServiceCreatedEvent`,
     `MedicalServiceInfoUpdatedEvent`) — Jackson đọc/ghi `JsonNode` không cần type info.

   Giữ `lenientDeserialization()`. Nếu smoke test lộ ra một chỗ thật sự cần type info thì bật lại và ghi
   lý do vào FINDINGS — biết sớm lúc store rỗng vẫn rẻ hơn biết muộn.

3. **`@AggregateRoot(type = "<SimpleName>")`** cho mọi aggregate. Không bắt buộc (store rỗng) nhưng miễn phí,
   và khoá luôn bẫy TRAPS **B2** cho các bước sau.

4. **Test:** round-trip qua serializer cho mỗi event có `JsonNode` và mỗi event có collection — serialize
   rồi deserialize, assert bằng object ban đầu, và assert payload **không** chứa chuỗi `@class`.
   Test này chạy được không cần hạ tầng; giữ trong `mvn test` để chặn hồi quy.

**Verify:**

```bash
mvn -Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full test
```

rồi chạy compose dev, đặt một lịch hẹn, và xem payload thật trong dashboard `:8024`:
`payloadType` phải là type ổn định, JSON không có `@class`.

```bash
# read side không được có gì rơi vào DLQ
psql -U booking -d <db> -c "SELECT processing_group, count(*) FROM dead_letter_entry GROUP BY 1;"
```

Bảng DLQ do `JpaSequencedDeadLetterQueue` sinh, `ddl-auto=update` tự tạo, tên mặc định `dead_letter_entry`
— xác nhận bằng `\dt` ở lần chạy đầu. Repo không có endpoint xem/replay DLQ nên phải query tay; log
`[DLQ] Parked event …` (`EventProcessorErrorHandlingConfig`) là dấu hiệu sớm nhất.

**STOP nếu:** payload vẫn còn `@class`, hoặc `dead_letter_entry` khác rỗng.

---

## S1.6 — DB & Quartz

1. `db/postgres/init/init-db.sh`: tạo `identity_db`, `booking_db`, `clinical_db`, `platform_db`,
   `vector_db` (giữ). Bỏ các DB cũ khỏi script.
2. Áp `init-quartz.sql` cho `identity_db`, `booking_db`, `clinical_db`, `platform_db` (TRAPS **B6**).
   Hiện script chỉ áp cho `booking_db`, `auth_db`, `examination_flow_db`.
3. Tạo DB mới rỗng, **không** copy bảng, không copy `token_entry`/`saga_entry` (D5) — chúng cũng đã rỗng.
4. Seed lại từ đầu bằng `/migrate/**` + `demo-import/demo_csv_import.sh` (D5) — không có read model cũ nào
   để replay.

> Ở bước 1 `docker compose down -v` vô hại (không có dữ liệu để mất). Từ bước 2 thì phải hỏi trước
> (TRAPS **D9**) — lúc đó store đã có event thật.

**Verify:** `psql -U booking -l` thấy 5 DB mới; `dt` trong `booking_db` có `token_entry`, `QRTZ_*`;
seed chạy xong thì read model có dữ liệu demo.

---

## S1.7 — Docker

Theo `refactor_docker.md`.

### 1. `.dockerignore` ở repo root (TRAPS **D2**)

```
**/target
**/bin
**/.git
**/logs
.env*
AIService/venv
AIService/.venv
db/postgres/data
db/redis/data
docs
```

### 2. Dockerfile multi-stage cho mỗi service (context = repo root, TRAPS **D1**)

```dockerfile
# syntax=docker/dockerfile:1.7
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace
COPY pom.xml .
COPY platform-starter/pom.xml platform-starter/
COPY identity-contract/pom.xml identity-contract/
# ... các contract khác ...
COPY booking-service/pom.xml booking-service/
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -pl booking-service -am dependency:go-offline
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests -pl booking-service -am package

FROM eclipse-temurin:21-jre-alpine AS runtime
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /workspace/booking-service/target/*.jar app.jar
RUN chown -R app:app /app
USER app
EXPOSE 8086
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
ENTRYPOINT ["sh","-c","exec java $JAVA_OPTS -jar /app/app.jar"]
```

- `ENTRYPOINT` dạng `sh -c` là bắt buộc để `JAVA_OPTS` có hiệu lực (TRAPS **D3**).
- Image runtime là `jre-alpine` (có busybox `wget` cho healthcheck — TRAPS **D4**).
- Gateway hiện đang dùng `eclipse-temurin:17-jre-alpine` — đưa về 21 cho đồng bộ với parent pom.
- Nếu image build không có `mvn`: dùng `maven:3.9-eclipse-temurin-21-alpine` cho stage build.

### 3. Ba file compose (không nhân bản Dockerfile)

| File | Vai trò |
|---|---|
| `docker-compose.yml` | **base**: infra (postgres, redis, axon-server) + 4 service + gateway, `build.context: .`, healthcheck, network, biến môi trường chung |
| `docker-compose.dev.yml` | **override dev**: image JDK, mount source + `m2-cache`, `command: mvn spring-boot:run -pl <module>`, port 5005, `SPRING_PROFILES_ACTIVE=dev`, DevTools |
| `docker-compose.prod.yml` | **override prod**: nginx + SSL, `restart: always`, không expose port service ra ngoài (chỉ qua nginx), không 5005 |

Chạy: `docker compose -f docker-compose.yml -f docker-compose.dev.yml up`
và `docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build`.
`docker-compose.deploy.yml` cũ → xoá sau khi `docker-compose.prod.yml` chạy được trên EC2.

Dev service mẫu:

```yaml
  booking-service:
    image: maven:3.9-eclipse-temurin-21
    working_dir: /workspace
    command: mvn -o -pl booking-service -am spring-boot:run -Dspring-boot.run.jvmArguments="-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005"
    volumes:
      - .:/workspace
      - m2-cache:/root/.m2
    ports: ["8086:8086", "5005:5005"]
    environment:
      - SPRING_PROFILES_ACTIVE=dev
```

(Mỗi service dev một port debug khác nhau: 5005, 5006, 5007… nếu chạy song song.)

### 4. Bỏ `version:`, bỏ `container_name`, giữ `networks`, giữ healthcheck (TRAPS **D10**).

### 5. Sửa hostname ở mọi nơi (TRAPS **D11**): gateway properties ×3, `nginx/`, `AIService/app/config/settings.py`,
`.env.prod.example`, `ec2.push.sh`.

**Verify:**

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d
docker compose ps            # tất cả healthy
docker compose logs -f booking-service   # sửa 1 file .java -> thấy restart
docker compose -f docker-compose.yml build  # prod image build được
docker image ls | grep c46   # kích thước image < ~250MB
```

Attach debugger vào `localhost:5005` và đặt breakpoint trong một controller.

---

## S1.8 — Smoke test + cập nhật tài liệu

**Smoke test bắt buộc (qua gateway `http://localhost:8080`):**

1. `POST /api/auth/login` → 200, có access token.
2. `GET /api/staff/...`, `GET /api/department/...` → 200 (identity gộp OK).
3. `GET /api/medical-package/...` → 200 (booking gộp OK, replica department vẫn dựng được).
4. `POST /api/slot/...` rồi `POST /api/booking/...` → saga chạy: email OTP gửi đi, patient được tạo,
   appointment xuất hiện ở `GET /api/appointments/...`.
5. `POST /api/medical-form/...` → queue item + invoice được tạo (`GET /api/payment/invoices/...`).
6. `POST /api/payment/ipn/...` (giả lập VNPay, không JWT) → 200.
7. `GET /api/examination/...` → 200.
8. WebSocket `/ws/exam-workflow/**` kết nối được kèm JWT.
9. `POST /api/files/...` upload CSV → booking nhận `CsvFileUploadedEvent`.
10. **Event contract**: xem payload của event vừa sinh trong dashboard `:8024` — `payloadType` là event type
    ổn định, JSON không chứa `@class` (S1.5).

**Cập nhật tài liệu (Definition of Done — TRAPS E3):**

- `CLAUDE.md`: danh sách module mới, lệnh build mới (`-pl platform-starter,... install`), layout package mới,
  luật "service không import package của service khác, chỉ import `<y>-contract`", và ghi rõ event dùng
  **event type ổn định** (đổi tên/package class event không phá store, nhưng đổi type string thì có).
- `readme.md`: bảng service/port/DB mới, hướng dẫn chạy dev/prod compose mới.
- `docs/refactor/FINDINGS.md`: những thứ đã ghi nhận mà chưa sửa.

**Definition of Done bước 1:** xem `00-overview.md#7`.

---

## Commit của bước 1

Sau khi S1.8 xanh, squash toàn bộ checkpoint `wip:` thành **một** commit (TRAPS **E1**):

```
refactor: 12 modules -> 4 services + gateway

- CommonService -> platform-starter (auto-configuration) + 4 contract theo context
- identity = Auth + Staff; booking = Patient + Booking + MedicalPackage + Payment;
  clinical = Examination + ExaminationFlow; platform = Notification + File
- event type ổn định thay cho FQN, bỏ defaultTyping (store rỗng nên không cần upcaster)
- parent pom duy nhất, Docker multi-stage + compose dev/prod tách bạch
- REST path, field DTO và ErrorResponse không đổi (D2)
```

**Không** push nhánh còn commit `wip:`.
