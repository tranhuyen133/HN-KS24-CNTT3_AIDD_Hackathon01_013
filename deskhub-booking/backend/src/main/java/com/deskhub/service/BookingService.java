package com.deskhub.service;

import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingExtensionRepository;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_BOOKING_DAYS = 14;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE);

  private final BookingRepository bookingRepository;
  private final BookingExtensionRepository bookingExtensionRepository;
  private final ZoneRepository zoneRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      BookingExtensionRepository bookingExtensionRepository,
      ZoneRepository zoneRepository,
      @Value("${deskhub.today:2026-12-15}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.bookingExtensionRepository = bookingExtensionRepository;
    this.zoneRepository = zoneRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Number of days of a period, counting both the first and the last day. */
  public static int lengthOf(LocalDate startDate, LocalDate endDate) {
    return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
  }

  public List<Zone> listZones() {
    return zoneRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String zoneTypeFilter, String keyword) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    ZoneType zoneType = null;
    if (zoneTypeFilter != null && !zoneTypeFilter.isEmpty()) {
      try {
        zoneType = ZoneType.valueOf(zoneTypeFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid zoneType filter");
      }
    }

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (zoneType != null) {
      final ZoneType targetZoneType = zoneType;
      bookings = bookings.stream().filter(b -> b.getZone().getZoneType() == targetZoneType).toList();
    }
    String trimmed = keyword == null ? "" : keyword.trim();
    if (!trimmed.isEmpty()) {
      String lowerKeyword = trimmed.toLowerCase(Locale.ROOT);
      bookings = bookings.stream()
          .filter(b -> b.getCustomerName().toLowerCase(Locale.ROOT).contains(lowerKeyword))
          .toList();
    }
    return bookings;
  }

  public Booking checkIn(Long id) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED bookings can check in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getStartDate()) || today.isAfter(booking.getEndDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed within the booking period");
    }
    booking.setStatus(BookingStatus.ACTIVE);
    return bookingRepository.save(booking);
  }

  private int parseExtraDays(Object rawExtraDays) {
    if (!(rawExtraDays instanceof Number num) || rawExtraDays instanceof Double || rawExtraDays instanceof Float) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer between 1 and 10");
    }
    long val = num.longValue();
    if (val < 1 || val > 10) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer between 1 and 10");
    }
    return (int) val;
  }

  @Transactional
  public Map<String, Object> extendBooking(Long id, Object rawExtraDays) {
    int extraDays = parseExtraDays(rawExtraDays);

    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (!ACTIVE_STATUSES.contains(booking.getStatus())) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED or ACTIVE bookings can be extended");
    }
    LocalDate today = getToday();
    if (booking.getEndDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot extend an overdue booking");
    }
    if (booking.getExtensionCount() >= 3) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum 3 extensions reached");
    }

    int customerTotalDays = bookingRepository.findAllByOrderByIdAsc().stream()
        .filter(b -> ACTIVE_STATUSES.contains(b.getStatus()))
        .filter(b -> b.getCustomerName().equalsIgnoreCase(booking.getCustomerName()))
        .mapToInt(b -> lengthOf(b.getStartDate(), b.getEndDate()))
        .sum() + extraDays;
    if (customerTotalDays > 20) {
      throw new ApiException(HttpStatus.CONFLICT, "Customer total active/reserved days cannot exceed 20");
    }

    LocalDate oldEndDate = booking.getEndDate();
    LocalDate newEndDate = oldEndDate.plusDays(extraDays);
    Zone zone = booking.getZone();
    List<Booking> holding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES).stream()
        .filter(other -> !other.getId().equals(booking.getId()))
        .toList();
    for (LocalDate day = oldEndDate.plusDays(1); !day.isAfter(newEndDate); day = day.plusDays(1)) {
      final LocalDate current = day;
      long used = holding.stream()
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (used >= zone.getSeatCount()) {
        throw new ApiException(HttpStatus.CONFLICT, "Zone is full on " + current);
      }
    }

    int dailyRate = zone.getDailyRate();
    int fullDays = Math.min(extraDays, 5);
    int discountedDays = Math.max(extraDays - 5, 0);
    int fee = fullDays * dailyRate + (int) Math.round(discountedDays * dailyRate * 0.7);

    booking.setEndDate(newEndDate);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee(booking.getExtensionFee() + fee);
    Booking saved = bookingRepository.save(booking);

    BookingExtension ext = new BookingExtension();
    ext.setBooking(saved);
    ext.setOldEndDate(oldEndDate);
    ext.setNewEndDate(newEndDate);
    ext.setExtraDays(extraDays);
    ext.setFee(fee);
    ext.setExtendedOn(today);
    bookingExtensionRepository.save(ext);

    List<BookingExtension> history = bookingExtensionRepository.findByBookingIdOrderByIdAsc(saved.getId());
    return Map.of("booking", saved, "fee", fee, "history", history);
  }

  public List<BookingExtension> getExtensions(Long id) {
    if (!bookingRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found");
    }
    return bookingExtensionRepository.findByBookingIdOrderByIdAsc(id);
  }

  public Booking checkout(Long id, Object rawCardReturned) {
    if (!(rawCardReturned instanceof Boolean cardReturned)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cardReturned must be a boolean");
    }
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only ACTIVE bookings can check out");
    }

    LocalDate today = getToday();
    int overdue = Math.max(0, (int) ChronoUnit.DAYS.between(booking.getEndDate(), today));
    int overstayFee = booking.getZone().getDailyRate() * Math.min(overdue, 3);
    int cardFee = cardReturned ? 0 : 200000;
    int totalDeduction = overstayFee + cardFee;
    int refundAmount = Math.max(0, booking.getDeposit() - totalDeduction);
    int extraCharge = Math.max(0, totalDeduction - booking.getDeposit());

    booking.setOverstayFee(overstayFee);
    booking.setCardFee(cardFee);
    booking.setRefundAmount(refundAmount);
    booking.setExtraCharge(extraCharge);
    booking.setStatus(BookingStatus.COMPLETED);
    booking.setCheckoutDate(today);
    return bookingRepository.save(booking);
  }

  public Map<String, Object> getMonthlyReport(String month) {
    if (month == null || !month.matches("^\\d{4}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be in YYYY-MM format");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(month);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be in YYYY-MM format");
    }

    List<Booking> completed = bookingRepository.findAllByOrderByIdAsc().stream()
        .filter(b -> b.getStatus() == BookingStatus.COMPLETED)
        .filter(b -> b.getCheckoutDate() != null && YearMonth.from(b.getCheckoutDate()).equals(targetMonth))
        .toList();

    Map<String, Map<String, Integer>> byZoneType = new LinkedHashMap<>();
    for (ZoneType type : List.of(ZoneType.OPEN, ZoneType.QUIET, ZoneType.PRIVATE)) {
      byZoneType.put(type.name(), new LinkedHashMap<>(Map.of("count", 0, "revenue", 0)));
    }

    int totalCount = 0;
    int totalRevenue = 0;
    for (Booking b : completed) {
      int revenue = b.getBookingFee() + b.getExtensionFee() + b.getOverstayFee() + b.getCardFee();
      String typeKey = b.getZone().getZoneType().name();
      Map<String, Integer> entry = byZoneType.get(typeKey);
      entry.put("count", entry.get("count") + 1);
      entry.put("revenue", entry.get("revenue") + revenue);
      totalCount += 1;
      totalRevenue += revenue;
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("month", month);
    result.put("byZoneType", byZoneType);
    result.put("totalCount", totalCount);
    result.put("totalRevenue", totalRevenue);
    return result;
  }

  /** True when on at least one day of the period every seat of the zone is held by another booking. */
  private boolean isZoneFull(Zone zone, LocalDate start, LocalDate end) {
    List<Booking> holding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES);
    for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
      final LocalDate current = day;
      long used = holding.stream()
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (used >= zone.getSeatCount()) {
        return true;
      }
    }
    return false;
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getZoneId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "zoneId is required");
    }
    Zone zone = zoneRepository.findById(request.getZoneId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zone not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    int days = lengthOf(startDate, endDate);
    if (days > MAX_BOOKING_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 days");
    }
    if (isZoneFull(zone, startDate, endDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one day of this period");
    }

    Booking booking = new Booking();
    booking.setZone(zone);
    booking.setCustomerName(request.getCustomerName().trim());
    booking.setStartDate(startDate);
    booking.setEndDate(endDate);
    booking.setBookingFee(days * zone.getDailyRate());
    booking.setDeposit(zone.getDeposit());
    booking.setStatus(BookingStatus.RESERVED);
    return bookingRepository.save(booking);
  }
}
