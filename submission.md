# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:**
- **Lớp:**
- **Link repository GitHub:**
- **Hệ điều hành:** (Windows / macOS)
- **Phiên bản Java, Node.js:**

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):

```text
(Ghi tại đây)
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `bui`, tìm có dấu cách ở đầu, loại khu sai, check-in chưa tới ngày, check-in đơn không tồn tại).

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` trong `calculateExtensionFee` | Trong `@Transactional`, Hibernate lưu luôn giá đã giảm 70% vào bảng `zones`. VD: gia hạn đơn `#10` (Open Hall B, giá `100000`) thêm `8` ngày làm `daily_rate` của khu bị đổi vĩnh viễn thành `70000` cho mọi đơn sau. | Không gọi `zone.setDailyRate(...)`; dùng biến cục bộ `int discountedRate = (int) Math.round(zone.getDailyRate() * 0.7);` để tính `fee`. |
| 2 | `findByCustomerNameAndStatusNot(booking.getCustomerName(), BookingStatus.COMPLETED)` trong `heldDaysOfOtherBookings` | Chỉ loại `COMPLETED` nên tính cả đơn `CANCELLED` vào hạn mức 20 ngày. VD: `Ly Hoang Yen` có `#11` (`RESERVED`, 4 ngày) và `#12` (`CANCELLED`, 12 ngày); gia hạn `#11` thêm `8` ngày (thực tế `4 + 8 = 12 <= 20`) bị tính thành `4 + 12 + 8 = 24 > 20` và báo lỗi `409`. | Chỉ lọc các đơn có trạng thái trong `ACTIVE_STATUSES` (`RESERVED`, `ACTIVE`). |
| 3 | `heldDaysOfOtherBookings(booking) + lengthOf(booking.getStartDate(), newEndDate)` trong `extendBooking` | `heldDaysOfOtherBookings` không loại trừ chính `booking` đang gia hạn, làm đếm trùng đơn hiện tại 2 lần. VD: `Nguyen Minh Anh` có `#1` (5 ngày) và `#7` (10 ngày); gia hạn `#1` thêm `5` ngày (thực tế `10 + 10 = 20 <= 20`) bị tính thành `(5 + 10) + 10 = 25 > 20` và trả `409`. | Loại trừ `booking.getId()` trong `heldDaysOfOtherBookings` hoặc tính `otherDays + lengthOf(startDate, newEndDate)` với `other.getId() != booking.getId()`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
(Dán kết quả tại đây)
```
