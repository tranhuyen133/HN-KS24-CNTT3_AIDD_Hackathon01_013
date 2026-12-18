package com.deskhub.controller;

import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.model.Booking;
import com.deskhub.service.BookingService;
import com.deskhub.model.BookingExtension;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
  private final BookingService bookingService;

  public BookingController(BookingService bookingService) {
    this.bookingService = bookingService;
  }

  @GetMapping
  public Map<String, List<Booking>> listBookings(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String zoneType,
      @RequestParam(required = false) String q) {
    return Map.of("bookings", bookingService.listBookings(status, zoneType, q));
  }

  @PostMapping
  public ResponseEntity<Map<String, Booking>> createBooking(@RequestBody CreateBookingRequest request) {
    Booking created = bookingService.createBooking(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("booking", created));
  }

  @PostMapping("/{id}/check-in")
  public Map<String, Booking> checkIn(@PathVariable Long id) {
    return Map.of("booking", bookingService.checkIn(id));
  }

  @PostMapping("/{id}/extend")
  public Map<String, Object> extendBooking(
      @PathVariable Long id,
      @RequestBody(required = false) Map<String, Object> body) {
    Object rawExtraDays = body == null ? null : body.get("extraDays");
    return bookingService.extendBooking(id, rawExtraDays);
  }

  @GetMapping("/{id}/extensions")
  public Map<String, List<BookingExtension>> getExtensions(@PathVariable Long id) {
    return Map.of("extensions", bookingService.getExtensions(id));
  }

  @PostMapping("/{id}/checkout")
  public Map<String, Booking> checkout(
      @PathVariable Long id,
      @RequestBody(required = false) Map<String, Object> body) {
    Object rawCardReturned = body == null ? null : body.get("cardReturned");
    return Map.of("booking", bookingService.checkout(id, rawCardReturned));
  }
}
