# Implementation Plan

## Step 1: 4.1 Search, Filter & Check-in (BE + FE)
- BE: Update `BookingService.listBookings` to trim + case-insensitive match `q` and filter by `zoneType`; add `POST /api/bookings/{id}/checkin`.
- FE: Add `zoneType` filter dropdown and Check-in button for `RESERVED` bookings in `App.jsx` & `bookingsApi.js`.
- Verify:
  ```bash
  curl -s "http://localhost:8080/api/bookings?q=%20minh%20&zoneType=OPEN"
  # Expected: 200, returns bookings #1, #7 (Nguyen Minh Anh in Open Hall A)

  curl -s -X POST http://localhost:8080/api/bookings/1/checkin
  # Expected: 200, booking #1 status becomes ACTIVE

  curl -s -X POST http://localhost:8080/api/bookings/2/checkin
  # Expected: 409 {"error":"Check-in is only allowed within the booking period"} (startDate 2026-12-17 > TODAY 2026-12-15)
  ```

## Step 2: 4.2 Extend Booking (BE)
- DB/BE: Add `booking_extensions` table in `init.sql` (and JPA entity/repository), implement `POST /api/bookings/{id}/extend` with 3-extension limit, 20-day cap, 100%/70% fee, and zone capacity check.
- Verify:
  ```bash
  curl -s -X POST http://localhost:8080/api/bookings/3/extend -H "Content-Type: application/json" -d '{"extraDays":2}'
  # Expected: 409 {"error":"Zone is full on 2026-12-18"} (conflict with #4)

  curl -s -X POST http://localhost:8080/api/bookings/3/extend -H "Content-Type: application/json" -d '{"extraDays":1}'
  # Expected: 200, booking #3 endDate=2026-12-17, extensionCount=1, extensionFee=300000

  curl -s -X POST http://localhost:8080/api/bookings/9/extend -H "Content-Type: application/json" -d '{"extraDays":1}'
  # Expected: 409 {"error":"Maximum 3 extensions reached"}
  ```

## Step 3: 4.2 Extend Booking (FE)
- FE: Add Extend action/form on `RESERVED`/`ACTIVE` rows in `App.jsx` & `bookingsApi.js`, displaying updated `endDate`, `extensionFee`, and error banners.
- Verify:
  ```bash
  npm run build
  # Expected: Vite build succeeds with 0 errors
  ```

## Step 4: 4.3 Checkout (BE + FE)
- BE: Add `POST /api/bookings/{id}/checkout` with overstay fee (capped at 3 days, 150%/day), card fee (`200000`), `refundAmount`, and `extraCharge`.
- FE: Add Checkout button + `cardLost` checkbox for `ACTIVE` bookings in `App.jsx`.
- Verify:
  ```bash
  curl -s -X POST http://localhost:8080/api/bookings/5/checkout -H "Content-Type: application/json" -d '{"cardLost":false}'
  # Expected: 200, booking #5 (endDate 2026-12-14, TODAY 2026-12-15 -> 1 day overstay): overstayFee=150000, refundAmount=50000, extraCharge=0, status=COMPLETED

  curl -s -X POST http://localhost:8080/api/bookings/6/checkout -H "Content-Type: application/json" -d '{"cardLost":true}'
  # Expected: 200, booking #6 (endDate 2026-12-10, 5 days late -> capped 3 days): overstayFee=810000, cardFee=200000, refundAmount=0, extraCharge=510000
  ```

## Step 5: 4.3 Monthly Report (BE + FE)
- BE: Add `GET /api/reports/monthly?month=YYYY-MM` aggregating `COMPLETED` bookings by `checkoutDate`.
- FE: Add month selector and summary table/cards in `App.jsx`.
- Verify:
  ```bash
  curl -s "http://localhost:8080/api/reports/monthly?month=2026-11"
  # Expected: 200, totalBookings=4 (#13, #14, #15, #22)

  npm run build
  # Expected: Vite build succeeds with 0 errors
  ```
