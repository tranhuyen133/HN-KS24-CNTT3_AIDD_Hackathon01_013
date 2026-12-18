# DeskHub Booking Specification

## 4.1 Search, Filter & Check-in

### `GET /api/bookings`
- Query params (all optional):
  - `status`: `RESERVED | ACTIVE | COMPLETED | CANCELLED` (invalid -> `400 {"error":"Invalid status filter"}`)
  - `zoneType`: `OPEN | QUIET | PRIVATE` (invalid -> `400 {"error":"Invalid zoneType filter"}`)
  - `q`: customer name keyword; trim whitespace and match case-insensitively (`toLowerCase()`). Empty/whitespace-only `q` returns all.

### `POST /api/bookings/{id}/checkin`
- Booking not found -> `404 {"error":"Booking not found"}`
- Status != `RESERVED` -> `409 {"error":"Only RESERVED bookings can check in"}`
- `TODAY < startDate` or `TODAY > endDate` -> `409 {"error":"Check-in is only allowed within the booking period"}`
- Success: set `status = ACTIVE`, save and return `200 {"booking": ...}`.

## 4.2 Extend Booking

### Database
- Table `booking_extensions`:
  - `id BIGINT AUTO_INCREMENT PRIMARY KEY`
  - `booking_id BIGINT NOT NULL` (FK -> `bookings(id)`)
  - `extra_days INT NOT NULL`
  - `fee INT NOT NULL`
  - `created_date DATE NOT NULL`

### `POST /api/bookings/{id}/extend`
- Request body: `{"extraDays": <int>}`
- Validations:
  - Booking not found -> `404 {"error":"Booking not found"}`
  - `extraDays == null || extraDays <= 0` -> `400 {"error":"extraDays must be a positive integer"}`
  - Status not in `{RESERVED, ACTIVE}` -> `409 {"error":"Only RESERVED or ACTIVE bookings can be extended"}`
  - `extensionCount >= 3` -> `409 {"error":"Maximum 3 extensions reached"}`
  - Total days `lengthOf(startDate, endDate) + extraDays > 20` -> `409 {"error":"Total booking duration cannot exceed 20 days"}`
- Zone capacity rule (self-decided):
  - Check each added day from `endDate + 1` to `endDate + extraDays`.
  - Count other `RESERVED`/`ACTIVE` bookings in the same zone covering that day (excluding the current booking).
  - If `used >= zone.seatCount` on any added day -> `409 {"error":"Zone is full on YYYY-MM-DD"}`, do not modify the booking.
  - Rationale: prevents overbooking without silently changing the customer's zone.
  - Test cases (with `init.sql`): `#3` + 2 days -> `409` because `2026-12-18` is held by `#4`; `#3` + 1 day -> `200` (`endDate` becomes `2026-12-17`).
- Fee calculation:
  - If `TODAY <= endDate`: `fee = extraDays * zone.dailyRate` (100%).
  - If `TODAY > endDate`: `fee = extraDays * zone.dailyRate * 70 / 100` (70%).
- Update: `endDate = endDate.plusDays(extraDays)`, `extensionCount += 1`, `extensionFee += fee`; insert row into `booking_extensions` with `created_date = TODAY`.
- Return `200 {"booking": ..., "extension": ...}`.

## 4.3 Checkout & Monthly Report

### `POST /api/bookings/{id}/checkout`
- Request body: `{"cardLost": <boolean>}` (default `false` if omitted)
- Validations:
  - Booking not found -> `404 {"error":"Booking not found"}`
  - Status != `ACTIVE` -> `409 {"error":"Only ACTIVE bookings can check out"}`
  - `TODAY < startDate` -> `409 {"error":"Cannot check out before startDate"}`
- Fee calculation:
  - `overstayDays = max(0, ChronoUnit.DAYS.between(endDate, TODAY))`
  - `overstayFee = min(overstayDays, 3) * zone.dailyRate * 150 / 100` (capped at 3 days, 150%/day)
  - `cardFee = cardLost ? 200000 : 0`
  - `totalDeduction = overstayFee + cardFee`
  - `refundAmount = max(0, deposit - totalDeduction)`
  - `extraCharge = max(0, totalDeduction - deposit)`
- Update: `status = COMPLETED`, `checkoutDate = TODAY`, `overstayFee`, `cardFee`, `refundAmount`, `extraCharge`.
- Return `200 {"booking": ...}`.

### `GET /api/reports/monthly?month=YYYY-MM`
- Validate `month` matches `YYYY-MM` -> `400 {"error":"month must be in YYYY-MM format"}`.
- Aggregate `COMPLETED` bookings where `checkoutDate` falls in `month`:
  - `totalBookings`: count
  - `totalRevenue`: sum of `bookingFee + extensionFee + overstayFee + cardFee`
  - `totalRefund`: sum of `refundAmount`
  - `totalExtraCharge`: sum of `extraCharge`
  - `byZoneType`: breakdown for `OPEN`, `QUIET`, `PRIVATE`.

## Edge Cases & Out of Scope
- Edge cases: `q` with leading/trailing spaces or mixed case; extending when `TODAY > endDate` (70% rate); checkout on `endDate` (0 overstay); checkout > 3 days late (capped at 3 days); `totalDeduction > deposit` (`refundAmount = 0`, `extraCharge > 0`); month with 0 completed bookings.
- Out of scope: authentication/login, online payment gateway, partial-day/hourly bookings, zone transfer on extension, booking cancellation API.
