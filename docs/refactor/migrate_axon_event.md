### B1 — Các bước migrate

**1. Audit & backup Event Store**

* Backup trước khi thay đổi.
* Kiểm tra `payloadType`, `payload`, các `@class` và nested object.
* Xác định event nào đang phụ thuộc FQN Java.

**2. Thiết kế event contract mới**

* `payloadType` → stable event type, ví dụ `medical-package-created-v1`.
* Payload chỉ chứa data JSON, **không chứa `@class` / FQN**.
* Không serialize trực tiếp Aggregate/Domain Entity vào event.

**3. Thay đổi serializer**

* Bỏ `JacksonSerializer.defaultTyping()`.
* Cấu hình Jackson serializer để serialize JSON thuần.
* Kiểm tra event mới ghi vào Event Store không còn `@class`.

**4. Kiểm soát cách Axon resolve Event Type**

* Không chỉ sửa `payloadType` trong DB.
* Cần đảm bảo Axon biết:

  ```text
  medical-package-created-v1
          ↓
  MedicalPackageCreatedEvent.class
  ```
* Tùy serializer/Axon configuration có thể dùng **custom `RevisionResolver` / serializer configuration / event type resolver**.
* Mục tiêu là Java class/package có thể refactor mà **không thay đổi event type đã persist**.

**5. Xử lý Event cũ**

* Không nên UPDATE `payloadType` hàng loạt một cách đơn giản.
* Tạo **legacy mapping / compatibility layer / Upcaster** để Axon vẫn đọc được event cũ.
* Nếu event cũ ít hoặc môi trường chưa production → có thể migrate trực tiếp `payloadType` + payload.
* Production → ưu tiên giữ event cũ và xử lý bằng compatibility/upcaster.

**6. Version Event Schema**

```text
medical-package-created-v1
              ↓ breaking change
medical-package-created-v2
```

Event cũ không sửa; dùng **Upcaster** nếu cần chuyển v1 → v2 khi đọc.

**7. Replay & verify**

* Replay toàn bộ aggregate từ Event Store.
* Test event cũ + event mới + nested object + nhiều version.
* Đảm bảo state sau replay giống expected.

**8. Deploy theo thứ tự an toàn**

```text
Đọc được event cũ
      ↓
Deploy serializer/config mới
      ↓
Ghi event mới theo stable contract
      ↓
Verify replay
      ↓
Chỉ sau đó mới cleanup/migrate vật lý event cũ nếu cần
```

**Kết quả cần đạt:** Event Store phụ thuộc vào **event contract/version**, không phụ thuộc vào **FQN hoặc cấu trúc Java class**. Khi đổi package, rename class hoặc refactor domain model, **không phải migrate lại toàn bộ lịch sử event**.
