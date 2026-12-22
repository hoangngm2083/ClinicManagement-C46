# TRAPS — bẫy phải biết trước khi sửa code

> Đọc file này **trước mỗi sub-step**. Mỗi mục: bẫy → hậu quả → cách xử lý.
> Mục 🔴 là bẫy làm app **chết lúc khởi động** hoặc **hỏng dữ liệu**, không phải lỗi compile.

---

## A. Bẫy repo & build

**A1. 🔴 `*/bin/` chứa bản sao cũ của source.**
`AuthService/bin/src/...`, `BookingService/bin/...`, `CommonService/bin/...`, `ExaminationFlowService/bin/...`
(~300MB, do Eclipse sinh, **không** được git track). Grep/sed toàn repo sẽ khớp vào đó và bạn sẽ sửa nhầm
file chết. **Luôn** lọc:

```bash
grep -rn "pattern" --include=*.java . | grep -v /target/ | grep -v /bin/
find . -name "*.java" -not -path "*/target/*" -not -path "*/bin/*" -not -path "*/venv/*"
```

Sub-step đầu tiên xoá `*/bin/` và thêm vào `.gitignore`.

**A2. `ai-service/venv` + `ai-service/.venv`** có hàng chục nghìn file Python. Không grep toàn repo mà không lọc.

**A3. Lệnh Maven phải có 3 flag override** (JDK 25 + Lombok):
`-Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full`.
Thiếu → compile fail hàng loạt, **triệu chứng trông y hệt lỗi refactor**. Đừng sửa code để "chữa" lỗi này.

**A4. Thư viện dùng chung phải `install` trước khi build service lẻ**, hoặc dùng `-am`.
Lỗi `Could not resolve dependencies ... platform-starter:jar` = quên install, **không phải** thiếu class.
Tuyệt đối không "chữa" bằng cách copy class sang service.

**A5. Test đỏ sẵn.** Xem `00-overview.md#6`. So với `baseline-tests.txt` trước khi kết luận mình làm hỏng.

**A6. `git mv` chứ không phải tạo-mới-rồi-xoá.** Với ~600 file di chuyển, diff kiểu copy/delete không review được.

---

## B. Bẫy Axon (nguy hiểm nhất)

**B1. Event store lưu FQN — nhưng store đang rỗng, nên bước 1 không dính bẫy này.**
`payloadType` = tên class đầy đủ, và `CommonAxonConfig` bật `JacksonSerializer.defaultTyping()` nên payload
còn nhúng `@class` cho object lồng nhau. Bình thường đổi package ⇒ event cũ không đọc được ⇒ service chết
lúc replay. **Dữ liệu đã xoá hết (D1)** nên ở bước 1 không có gì để hỏng.

Kiểm tra trước khi tin điều đó — 30 giây, làm ở S1.0:

```bash
docker volume ls | grep -E "axon-(events|data)"     # phải rỗng
```

Ra kết quả nghĩa là có ai đó restore dữ liệu cũ: **dừng**, D1 phải quay lại phương án upcaster ở
`migrate_axon_event.md`. Dev lẫn EC2 đều đã xoá sạch (xác nhận 2026-09-21) nên bình thường lệnh này rỗng.

Bẫy này sống lại **từ bước 2**: lúc đó hệ thống đã chạy và có event thật. Vì vậy S1.5 chốt event type ổn định
ngay bây giờ, để lần đổi package sau không phải viết upcaster.

**B1b. Event store là Axon Server, không phải bảng Postgres.** Không có `domain_event_entry` để `psql`.
Muốn xem event thì dùng dashboard `:8024` (tab Search) hoặc REST API. `token_entry` trong DB service chỉ là
tracking token, không phải event. Nhớ điều này ở bước 2–3 khi cần audit.

**B2. Tên aggregate = simple class name.** `aggregateType` được persist theo simple name của class aggregate,
nên đổi tên/di chuyển aggregate sẽ lệch giá trị cũ. Store rỗng nên **bước 1 không bắt buộc**, nhưng thêm
`@AggregateRoot(type = "AppointmentAggregate")` lúc này là miễn phí và khoá luôn bẫy cho về sau — làm ở S1.5.

**B3. 🔴 Toàn bộ projection đang nằm trong processing group `default`** (chỉ `EmailVerificationProcessingSaga`
có `@ProcessingGroup` riêng). Một token duy nhất cho cả read side. Khi gộp service, handler của 2 service cũ
rơi vào cùng group ⇒ một handler lỗi làm đứng toàn bộ read side (có DLQ đỡ, nhưng vẫn phải test).
Nếu tách group mới (`@ProcessingGroup("booking-projections")`) thì **group mới = token mới = replay từ đầu**.
Ở bước 1 replay đó vô hại (store rỗng) nên đây là lúc rẻ nhất để đặt tên group tử tế; từ bước 2 phải theo
đúng quy trình ghim group ở `02-step2...`.

**B4. 🔴 `token_entry` rỗng ⇒ processor bắt đầu từ initial token.** Với DB mới (D5), kiểm tra Axon 4 trong
project đang dùng tail token (replay toàn bộ) hay head token — đọc `TrackingEventProcessorConfiguration`
và log lúc khởi động. Nếu là tail và có handler gây side effect (gửi email, gọi VNPay) thì
**replay sẽ gửi lại email thật**.

- Bước 1: store rỗng + Notification vẫn nhận **command** (command không được lưu, không replay) ⇒ không nguy hiểm.
- Bước 3: khi Notification chuyển sang nghe event ⇒ **bắt buộc** pin token = head cho group đó ở lần chạy
  đầu, **và** bảng dedupe theo `eventIdentifier`, **và** chặn theo timestamp. Xem `03-step3...#3.3`.

**B5. Saga store không di chuyển được.** `saga_entry` + `association_value_entry` gắn với DB cũ — hiện đều rỗng
nên bước 1 không vướng. Giữ mục này cho bước 2–3 và cho mọi lần deploy sau: chỉ refactor khi không có saga
in-flight, nếu không thì ngừng nhận booking mới, chờ deadline 10 phút, rồi deploy.

**B6. 🔴 Deadline dùng Quartz JDBC với `spring.quartz.jdbc.initialize-schema=never`.**
DB mới **không có bảng `QRTZ_*`** ⇒ service crash lúc khởi động. Phải chạy `infrastructure/db/postgres/init/init-quartz.sql`
cho mọi DB mới có saga/deadline: `identity_db`, `booking_db`, `clinical_db`, `platform_db`.
Hiện `init-db.sh` chỉ áp cho `booking_db`, `auth_db`, `examination_flow_db` — nhớ cập nhật danh sách.

**B7. `commandGateway.send()` (async) vs `sendAndWait()`.** Saga đang dùng `send`. Khi di chuyển code giữ
nguyên kiểu gọi — đổi sang `sendAndWait` trong saga sẽ deadlock hoặc đổi hành vi timeout.

**B8. Gộp service KHÔNG làm command/query nhanh hơn**: vẫn đi qua Axon Server. Đừng giả định in-process.

**B9. Field `transient` + `@JsonIgnore` trong Saga** (`commandGateway`, `deadlineManager`, `eventGateway`)
phải giữ nguyên, nếu không saga không serialize được. Đừng "dọn" thành constructor injection.

**B10. `@Retryable` + `TransientDataNotReadyException`** trong các projection (Booking `MedicalPackageProjection`)
đang được dùng như cơ chế chờ đồng bộ giữa service. Giữ nguyên ở bước 1–2; chỉ xử lý ở bước 3 nếu có yêu cầu riêng.

**B11. Freeze store của ArchUnit lưu kèm số dòng** (`… in (AuthServiceImpl.java:39)`). Sửa bất kỳ file nào
đang có vi phạm đóng băng là lệch số dòng ⇒ báo vi phạm **mới** dù không thêm gì. Chữa bằng cách **vá vi phạm
của file đó**, không phải ghi lại store. Xem `05-…#B11`.

**B12. Class do IDE biên dịch trong `target/` gây đỏ giả.** ECJ đặt tên lambda `lambda$0`, javac đặt
`lambda$<method>$0`; ArchUnit chỉ quy vi phạm trong lambda về method bao ngoài với tên kiểu javac. Luôn
`mvn clean` trước khi tin một rule freeze bị đỏ, và **không commit diff `archunit_store` từ lần chạy không
clean** — `FreezingArchRule` tự xoá dòng cũ khỏi store.

Triệu chứng không chỉ là rule đỏ: đã gặp một lần `mvn clean test` cả reactor chết ở `booking-service` với
**`package com.clinic.c46.booking.…domain.command does not exist`** cho chính package main của nó, trong khi
`target/classes` có đủ class. Chạy lại đúng lệnh đó thì xanh. Gặp `does not exist` cho package của chính
module đang build thì chạy lại trước, đừng đi sửa import.

**B13. `SecurityContext` không tự qua được thread của bus.** Nó là ThreadLocal, và handler chạy trên thread khác,
thường ở process khác. Đã xử lý bằng một cặp interceptor chuyển danh tính thành metadata của command/query rồi
dựng lại `Authentication` ở đầu nhận (`05-…#8.8`). Hai điều còn phải nhớ: **event không được gắn metadata này**
(replay sẽ chạy với quyền của người đã gây ra chuyện từ nhiều năm trước), và **message không có metadata `auth-actor`
thì ở lại anonymous** — fail closed, đừng "sửa" bằng cách coi vắng metadata là system.

**B14. Cửa sổ "event store rỗng" đang mở.** Đổi package/processing group, đổi shape event, xoá aggregate hiện
miễn phí. Cửa sổ đóng ngay khi có dữ liệu thật — mọi việc động tới event nên làm trước thời điểm đó.

---

## C. Bẫy Spring khi gộp service

**C1. 🔴 Trùng tên class đơn giản ⇒ trùng bean name ⇒ `ConflictingBeanDefinitionException` lúc khởi động.**
Các va chạm đã xác định chính xác:

| Nhóm gộp | Class trùng | Xử lý |
|---|---|---|
| booking (Patient + Booking + Package + Payment) | 🔴 `MedicalPackageProjection`, `MedicalPackageView`, `MedicalPackageViewRepository` (Booking giữ **replica**, MedicalPackage là **owner**) | Giữ bản của MedicalPackage (owner). Replica của Booking map `medical_package_rep`, owner map `medical_package`, khác cột — xem C1b trước khi xoá |
| clinical (Examination + ExaminationFlow) | 🔴 `ServiceRepView`, `ServiceRepViewProjector`, `ServiceRepViewRepository` | Giữ **bản của ExaminationFlow** (superset: có `processingPriority`, `departmentId`), xoá bản của Examination, sửa import + projector |
| identity (Auth + Staff) | – (Auth có `MigrateController`, Staff có `MigrationController` — **khác tên class**) | Không phải va chạm bean; va chạm là **path** `/migrate`, xem C3 |
| platform (Notification + File) | – | không có |

Trùng `@Table` khác tên class cũng chết: hai entity khác tên nhưng cùng `@Table` trong một persistence unit
(`medical_package_rep` hiện có ở cả Booking và ExaminationFlow — sau khi tách service thì **không** còn cùng DB,
nhưng phải kiểm tra lại sau mỗi lần gộp).

**C1b. Replica trở thành thừa sau khi gộp — nhưng đừng xoá vội.**
Gộp Patient + Booking + Package + Payment đặt bản gốc và bản replica vào **cùng một DB**:
`MedicalPackageView` (owner, `medical_package`) cạnh `MedicalPackageView` replica của Booking
(`medical_package_rep`), cạnh embeddable `MedicalPackageRep` của Payment, và `ServiceRepView` của Booking
cạnh `MedicalServiceView` của Package. Ở bước 1 **chỉ giải quyết va chạm tên** (đổi tên bản replica, ví dụ
`MedicalPackageRepView`) để app khởi động được — **không** hợp nhất dữ liệu, vì replica được dựng từ event
và có projector + `@Retryable` riêng (B10). Việc bỏ replica là quyết định của bước 2/3, ghi vào `FINDINGS.md`.

**C2. 🔴 Trùng `@Table(name=...)` với cột khác nhau.**
`ServiceRepView` của Examination và của ExaminationFlow đều map `medical_service_rep` nhưng khác cột.
Trong cùng persistence unit Hibernate còn cấm trùng **entity name** ⇒ chết lúc khởi động. Xử lý theo C1.

**C3. 🔴 Trùng `@RequestMapping` ⇒ `Ambiguous mapping`.**
`AuthService.MigrateController` = `/migrate` và `StaffService.MigrationController` = `/migrate`
⇒ gộp vào identity-service phải gộp thành một `IdentityMigrationController` (`/migrate/accounts`, `/migrate/staff`).
Nhóm booking: `PatientService.MigrationController` = `/migration`, `MedicalPackageService.MigrateController`
= `/migrate` — **không đụng nhau**, gộp lại chỉ để dọn, không bắt buộc.
(Các endpoint `/migrate`, `/migration` là seeder nội bộ, không thuộc hợp đồng D2 nên được phép đổi.)

**C4. Hai `@RestControllerAdvice` trong một app.** `BaseGlobalExceptionHandler` (vào qua `@Import`) +
`AuthService.GlobalExceptionHandler`. Sau khi gộp identity: chỉ giữ một advice kế thừa base, nếu không
thứ tự xử lý exception là không xác định.

**C5. 🔴 Configuration Axon/JPA phải được load từ `platform-starter`.**
Toàn bộ cấu hình Axon/Hikari/JPA (`axon.axonserver.servers`, `spring.jpa.hibernate.ddl-auto`,
`spring.datasource.hikari.maximum-pool-size`, `axon.deadline.persistent`) phải có từ `platform-starter`
auto-configuration hoặc `application*.properties` của từng service. Hôm nay file này được nạp **hai kiểu khác
nhau**: `CommonAxonConfig` dùng `@PropertySource("classpath:application-common.properties")`, còn
`PatientService` dùng `spring.config.import` — thống nhất một cách duy nhất khi chuyển sang starter.
Nếu lạc mất:
**không có lỗi compile, không có lỗi khởi động** — chỉ là Axon nối sai host, pool sai, `ddl-auto` biến mất ⇒
hỏng runtime rất khó lần.
Bắt buộc có test `@SpringBootTest` assert các property trên ở mỗi service.

**C6. Trùng `server.port` khi gộp.** 
- Auth 8081 → identity dùng **8081**
- Patient 8088 / Booking 8082 / Package 8086 / Payment 9098 → booking dùng **8086**
- Examination 9094 / ExamFlow 9093 → clinical dùng **9093**
- Notification 8081 / File 8084 → platform dùng **8084**

Port cũ biến mất ⇒ sửa gateway (3 file properties) + compose + `infrastructure/nginx/`.

**C7. Gateway có 3 file properties** (`application.properties`, `application-docker.properties`,
`application-local.properties`) lặp route. Sửa thiếu một file ⇒ local chạy được, docker gãy (hoặc ngược lại).
Chỉ số `routes[0..11]` phải liên tục và không trùng — hiện `routes[10]` đang nằm chen giữa `[6]` và `[7]`.

**C8. `security.public-paths` của gateway** phải giữ `/api/payment/ipn/**` (VNPay gọi từ ngoài, không có JWT)
và `/api/booking/**` (khách vãng lai đặt lịch). Mất là hỏng thanh toán / đặt lịch.

**C9. `ddl-auto=update` không bao giờ xoá hay sửa cột.** Sau khi gộp entity, bảng cũ còn cột thừa — vô hại
nhưng đừng nhầm là đã migrate xong. Với DB mới (D5) thì không gặp.

**C10. Nâng Boot 3.2.0 → 3.5.7 cho MedicalPackage/Staff/File** (D7) có thể lộ lỗi Hibernate 6.4→6.6
(naming strategy, `JsonNode` qua `@Convert`) và property bị bỏ. Làm thành **một sub-step riêng, build xanh rồi
mới gộp service** — đừng trộn với việc di chuyển package.

**C11. Axon 4.10.0 → 4.11.2** cho các module đang ở 4.10.0: kiểm tra `EventProcessingConfigurer`,
`JpaSequencedDeadLetterQueue` API còn đúng chữ ký không.

---

## D. Bẫy Docker

**D1. 🔴 Multi-stage build cần parent pom + contract module ⇒ build context phải là repo root.**
Giữ `build: ./XService` sẽ fail `Non-resolvable parent POM`. Dùng:

```yaml
build:
  context: .
  dockerfile: booking-service/Dockerfile
```

**D2. `.dockerignore` ở repo root là bắt buộc** khi context = root: loại `**/target`, `**/bin`,
`ai-service/venv`, `ai-service/.venv`, `.git`, `.env*`, `logs`, `infrastructure`.
Không có nó, mỗi lần build gửi hàng trăm MB vào daemon.

**D3. 🔴 `JAVA_OPTS` trong compose hiện đang bị bỏ qua.** `ENTRYPOINT ["java","-jar","/app.jar"]` (exec form)
không đọc biến môi trường. Đổi thành:

```dockerfile
ENTRYPOINT ["sh","-c","exec java $JAVA_OPTS -jar /app/app.jar"]
```

Hệ quả: `-Xmx512m` hiện **chưa từng có hiệu lực**; sau khi sửa, container có thể OOM ở chỗ trước đây không OOM.
Rà lại giá trị heap cho từng service trước khi bật.

**D4. Healthcheck.** `eclipse-temurin:21-jre-alpine` có `wget` (busybox) — giữ kiểu healthcheck cũ.
Đổi sang image Debian (`21-jre`) thì **không có** `wget`/`curl` ⇒ healthcheck fail im lặng ⇒
`depends_on: condition: service_healthy` treo vô hạn.

**D5. Non-root user + thư mục ghi.** Logback ghi `logs/` (compose đang bind mount `infrastructure/logs`). Với `USER app`
phải `chown` trong image và chú ý quyền trên bind mount ở EC2 Linux.

**D6. Dev compose cần JDK image + cache `.m2`.** `mvn spring-boot:run` không chạy trên image JRE.
Mount named volume `m2-cache:/root/.m2`, nếu không mỗi lần khởi động tải lại toàn bộ dependency.

**D7. DevTools trên Windows bind mount**: watcher hay bỏ sót ⇒ `spring.devtools.restart.poll-interval=2s`,
`quiet-period=1s`. `spring-boot-devtools` để `<optional>true</optional>` và chỉ bật ở profile dev.

**D8. Remote debug phải là `address=*:5005`** (không phải `address=5005`) mới attach được từ host:
`-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005`. Không expose 5005 ở prod.

**D9. 🔴 `docker compose down -v` xoá `pgdata` + `axon-events` + `axon-data`.**
Đúng ý đồ khi reset (D1) nhưng chỉ ở dev / khi đã chốt. Hỏi người dùng trước khi chạy.

**D10. `container_name` cố định chặn scale; `version: "3.9"` đã bị Compose v2 bỏ qua.** Gỡ khi refactor.

**D11. 🔴 Đổi tên service trong compose = đổi DNS nội bộ.** Phải sửa đồng bộ: compose (3 file),
gateway properties (3 file), `infrastructure/nginx/`, `ai-service/app/config/settings.py` (`clinic_api_base_url`),
`infrastructure/env/.env.prod.example`, `infrastructure/deploy/ec2.push.sh`. Sót một chỗ ⇒ 502 ở đúng một luồng.

**D12. `.env` được nạp qua `env_file` chỉ ở vài service** (ví dụ file-service). Khi gộp service, tập biến môi
trường phải là **hợp** của các service cũ: AWS\_\*, MAIL\_\*, VNP\_\*, JWT\_SECRET, PUBLIC\_BASE\_URL.
Thiếu một biến ⇒ app khởi động được nhưng chết khi chạy tới nhánh đó.

---

## E. Bẫy hành vi của model thực thi

**E1. Một bước lớn = một commit; sub-step chỉ là checkpoint.**
Lịch sử `main` chỉ nhận **ba** commit refactor (một cho mỗi bước). Nhưng làm 200+ file mà không có điểm lùi
là tự sát, nên trong lúc làm vẫn tạo checkpoint cục bộ:

```bash
# cuối mỗi sub-step, sau khi verify xanh
git add -A && git commit -m "wip: S1.3c booking merge"

# cuối bước, gộp lại thành một commit
git reset --soft $(git merge-base HEAD main)
git commit            # message của bước, xem cuối file 01/02/03
```

Không bao giờ push nhánh còn `wip:` lên PR. Build xanh mới đóng một sub-step. Không gộp hai sub-step vào
một lượt làm — checkpoint thưa thì `git checkout .` khi hỏng sẽ xoá nhiều hơn mức cần.

**E2. Không tự mở rộng phạm vi.** Thấy code xấu ngoài sub-step hiện tại → ghi vào `docs/refactor/FINDINGS.md`,
**không sửa**.

**E3. 🔴 `CLAUDE.md` đang mô tả kiến trúc CŨ** ("12 module gộp lại, CommonService, layout package cũ").
Sau mỗi bước phải **cập nhật `CLAUDE.md` trong sub-step cuối của bước đó** để ghi lại context map mới, package structure,
module mới, và build command mới. Nếu không, phiên sau đọc CLAUDE.md và làm ngược lại plan. Đây là Definition of Done, không phải việc phụ.

**E4. Khi CLAUDE.md mâu thuẫn với plan**: trong thời gian refactor **plan thắng**, và phải sửa CLAUDE.md
ngay trong bước đó.

**E5. Không đổi public API path / tên field DTO** (D2), kể cả khi tên đang xấu
(`spring.application.name=medical_package-service`, `FileService` viết hoa).
Tên **ứng dụng** và tên **route** là hai chuyện khác nhau.

**E6. Không đụng test cũ** ngoài sửa import/package. Không xoá test đang đỏ. Không viết lại assert.

**E7. Ngưỡng dừng khác nhau theo *loại* thay đổi.** Repo có 646 file `.java`; một sub-step di chuyển hàng loạt
(S1.2c ~330 import, S1.3c **223 file**) vốn đã chạm hàng trăm file — đếm file thô không nói lên điều gì.

| Loại thay đổi trong sub-step | Ngưỡng |
|---|---|
| `git mv` + đổi package + sửa import (cơ học, diff toàn `R`) | không giới hạn số file, nhưng **0 file sửa logic** |
| Sửa nội dung method / thêm class / đổi config | **>15 file ⇒ DỪNG** |
| Bất kỳ thay đổi nào ngoài mô tả sub-step | DỪNG ngay từ file đầu tiên |

Kiểm bằng `git diff --stat` + `git status`: sub-step cơ học mà xuất hiện `M` ở file không nằm trong danh sách
di chuyển là dấu hiệu đã vượt phạm vi. **DỪNG, báo cáo, không tự chia lại kế hoạch.**

**E8. Không chạy `docker compose down -v`, `git reset --hard`, `git clean -fd` khi chưa hỏi.**

**E9. Sau khi di chuyển hàng loạt, đếm lại file**: `find <đích> -name "*.java" | wc -l` phải khớp số file nguồn.
Sót file là lỗi im lặng phổ biến nhất khi refactor hàng loạt.

**E10. Chạy đúng lệnh verify ghi trong sub-step**, không tự thay bằng lệnh "tương đương".
