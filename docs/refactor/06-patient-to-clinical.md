# 06 — Chuyển `patient` từ booking sang clinical

Trạng thái: đã triển khai trên branch `refactor/patient-to-clinical`.

## Quyết định

- `patient` thuộc clinical.
  - `Lý do:` hồ sơ bệnh nhân sống theo lịch sử khám, không theo một lần đặt lịch.
- Nhận diện bệnh nhân cũ bằng số điện thoại + họ tên.
  - `Lý do:` dữ liệu đã có sẵn; người nhà dùng chung số vẫn tách được.
- Booking không giữ replica bệnh nhân. Booking chỉ giữ `temp_patient` cho lần đặt đang dở.
  - `Lý do:` thông tin bệnh nhân cần được giữ ở ít nơi nhất.

## Hiện trạng

- Mỗi lần đặt lịch sinh một `patientId` mới, không tìm người đã có.
- Đặt lịch thất bại thì saga xóa bệnh nhân vừa tạo.
- `PatientDeletedEvent` không có trong contract, nên `patient_rep` của clinical không bao giờ bị xóa.

## Luồng đặt lịch mới

1. Booking tìm trong `temp_patient` theo số điện thoại + họ tên.
2. Không có thì hỏi clinical qua một port (`PatientDirectory`).
3. Clinical có thì dùng `patientId` đó; không có thì booking sinh mới và lưu `temp_patient`.
4. Booking tạo lịch hẹn với `patientId`, tên, email.
5. Đặt lịch xong, booking phát `BookingCompletedEvent` kèm `patientId`, tên, số điện thoại, email.
6. Clinical tìm lại theo số điện thoại + họ tên. Đã có người thì dùng người cũ; chưa có thì tạo hồ sơ. Sau đó phát `PatientRegisteredEvent`.
7. Booking nhận event đó, chuyển lịch hẹn sang ID cũ nếu khác ID tạm, rồi xóa `temp_patient`.

- Clinical không trả lời ở bước 2: vẫn đặt lịch bằng ID tạm; bước 6 và 7 khớp lại khi clinical chạy.
- Đặt lịch thất bại: xóa `temp_patient`, trừ khi một lần đặt khác đang dùng nó.
- Cron chỉ dọn `temp_patient` của các lần đặt bỏ dở.
- `Không đổi:` không có command đi qua service khác (R13).
- `Không đổi:` email xác nhận vẫn gửi theo `BookingCompletedEvent`.
- `Đổi:` saga bỏ bước tạo và xóa aggregate bệnh nhân.

## Quy tắc nhận diện

- Họ tên: Unicode NFC, bỏ khoảng trắng thừa, không phân biệt hoa thường, giữ dấu.
- Số điện thoại: chỉ giữ chữ số, đổi `+84` thành `0`.
- Hàm chuẩn hóa nằm trong `clinical-contract`, hai service dùng chung.
- Trùng khóa nhưng email khác: cập nhật email mới nhất.
- Trùng khóa với bệnh nhân đã xóa mềm: khôi phục hồ sơ đó.
- Clinical giữ unique constraint trên khóa nhận diện; người đăng ký trước là chủ của khóa.

## Thông tin bệnh nhân còn lại ở booking

- Lịch hẹn giữ tên và email.
  - `Lý do:` cần cho email xác nhận và nhắc lịch.
- Hóa đơn không lưu; booking hỏi clinical khi dựng chi tiết hóa đơn và email biên lai.
  - `Rủi ro [Thấp]:` clinical hỏi booking lấy hóa đơn, booking hỏi ngược lại clinical.
- `Rủi ro [Trung bình]:` event store và `saga_entry` vẫn chứa tên, số điện thoại, email; cron không dọn được.

## Việc phải làm

1. `clinical-contract`: nhận `PatientCreatedEvent`, `PatientDeletedEvent`; thêm `PatientRegisteredEvent`, query tìm bệnh nhân, hàm chuẩn hóa.
   - Giữ nguyên chuỗi type (`patient-created-v1`, `patient-deleted-v1`), chỉ đổi tên class bên phải.
2. `clinical-service`: thêm area `patient` (aggregate, projector, REST `/patient`, `port/in`).
   - Giữ `@AggregateRoot(type = "PatientAggregate")`.
   - `examination` và `workflow` gọi qua `port/in`; bỏ `PatientRep`.
3. `booking-contract`: thêm tên, số điện thoại, email vào `BookingCompletedEvent`.
4. `booking-service`:
   - Bỏ area `patient`; thêm `temp_patient`, port `PatientDirectory` và adapter.
   - Sửa `BookingProcessingSaga`, `AppointmentAggregate`, `AppointmentProjection`.
   - `POST /appointments` vẫn nhận `patientId`, hỏi clinical để kiểm tra và lấy tên, email.
   - `InvoiceDetailsQueryHandler` lấy thông tin bệnh nhân từ clinical.
5. `api-gateway`: chuyển `/api/patient/**` sang route clinical (3 file properties).
6. Test: bệnh nhân cũ quay lại, hai lần đặt cùng lúc, clinical không trả lời rồi chạy lại, đặt thất bại; chạy lại luồng đặt lịch và luồng khám trên Docker.

## Dữ liệu cũ

- `Rủi ro [Cao]:` saga đặt lịch đang chạy dở không tương thích với saga mới.
- Bệnh nhân cũ: clinical tự dựng lại từ event `patient-created-v1`, không cần chuyển tay.
- Bảng `patient_view` (booking) và `patient_rep` (clinical) không còn dùng; xóa được.
- Môi trường dev: xóa `saga_entry` của booking nếu còn saga đang chạy dở.
- Có dữ liệu thật: cần kế hoạch riêng để chuyển `patient_view` và gộp bệnh nhân trùng.
