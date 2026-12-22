# 06 — Chuyển `patient` từ booking sang clinical

Trạng thái: đã chốt hướng, chưa triển khai. Làm thành PR riêng sau khi branch bước 3 được merge.

## Quyết định

- `patient` thuộc clinical.
  - `Lý do:` hồ sơ bệnh nhân sống theo lịch sử khám, không theo một lần đặt lịch.
- Nhận diện bệnh nhân cũ bằng số điện thoại + họ tên.
  - `Lý do:` dữ liệu đã có sẵn; người nhà dùng chung số vẫn tách được.
- Clinical giữ quy tắc nhận diện. Booking không tự tính `patientId`.

## Hiện trạng

- Mỗi lần đặt lịch sinh một `patientId` mới, không tìm người đã có.
- Đặt lịch thất bại thì saga xóa bệnh nhân vừa tạo.
- `PatientDeletedEvent` không có trong contract, nên `patient_rep` của clinical không bao giờ bị xóa.

## Luồng đặt lịch mới

1. Booking tạo lịch hẹn với tên, số điện thoại, email; chưa có `patientId`.
2. Xác nhận email xong, lịch hẹn tạo thành công, booking phát `BookingCompletedEvent` kèm thông tin liên hệ.
3. Clinical tìm bệnh nhân theo số điện thoại + họ tên; chưa có thì tạo.
4. Clinical phát `PatientRegisteredForAppointmentEvent` (`appointmentId`, `patientId`).
5. Booking gắn `patientId` vào lịch hẹn bằng command của chính nó.

- `Không đổi:` không có command đi qua service khác (R13).
- `Không đổi:` email xác nhận vẫn gửi theo `BookingCompletedEvent`.
- `Đổi:` saga bỏ bước tạo bệnh nhân và bước xóa khi hoàn tác.
- `Rủi ro [Trung bình]:` lịch hẹn chưa có `patientId` trong khoảng ngắn giữa bước 2 và bước 5.

## Quy tắc nhận diện

- Họ tên: Unicode NFC, bỏ khoảng trắng thừa, không phân biệt hoa thường, giữ dấu.
- Số điện thoại: chỉ giữ chữ số, đổi `+84` thành `0`.
- Trùng khóa nhưng email khác: cập nhật email mới nhất.
- Trùng khóa với bệnh nhân đã xóa mềm: khôi phục hồ sơ đó.
- Chống tạo trùng khi hai lịch đến cùng lúc: bảng khóa nhận diện trong clinical có unique constraint.

## Replica ở booking

- Booking giữ replica bệnh nhân cho lịch hẹn và hóa đơn.
- Xóa theo quy tắc chung: còn được lịch hẹn hoặc hóa đơn dùng thì xóa mềm, không thì xóa cứng.
- Lỗi replica hiện tại ở clinical không cần sửa riêng: clinical thành chủ dữ liệu.

## Việc phải làm

1. `clinical-contract`: nhận `PatientCreatedEvent`, `PatientDeletedEvent`, `PatientCreationFailedEvent` (nếu còn dùng); thêm `PatientRegisteredForAppointmentEvent`.
   - Giữ nguyên chuỗi type (`patient-created-v1`, `patient-deleted-v1`), chỉ đổi tên class bên phải.
2. `clinical-service`: thêm area `patient` (aggregate, projector, REST `/patient`, `port/in`).
   - Giữ `@AggregateRoot(type = "PatientAggregate")`.
   - `examination` và `workflow` gọi qua `port/in`; bỏ `PatientRep`.
3. `booking-contract`: thêm tên, số điện thoại, email vào `BookingCompletedEvent`.
4. `booking-service`: sửa `BookingProcessingSaga`, `AppointmentAggregate`, `AppointmentProjection`; bỏ area `patient`, thêm replica.
   - `POST /appointments` vẫn nhận `patientId`, kiểm tra trên replica.
5. `api-gateway`: chuyển `/api/patient/**` sang route clinical (3 file properties).
6. Test: nhận diện trùng, tạo đồng thời, saga mới, xóa mềm/cứng ở replica; chạy lại luồng đặt lịch và luồng khám trên Docker.

## Dữ liệu cũ

- `Rủi ro [Cao]:` saga đặt lịch đang chạy dở không tương thích với saga mới.
- Môi trường dev: xóa `saga_entry`, `patient_view`, `patient_rep` và tạo lại dữ liệu.
- Có dữ liệu thật: cần kế hoạch riêng để chuyển `patient_view` và gộp bệnh nhân trùng.
