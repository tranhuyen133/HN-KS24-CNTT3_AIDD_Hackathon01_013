package com.deskhub.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "booking_extensions")
public class BookingExtension {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "booking_id", nullable = false)
  private Booking booking;

  @Column(name = "old_end_date", nullable = false)
  private LocalDate oldEndDate;

  @Column(name = "new_end_date", nullable = false)
  private LocalDate newEndDate;

  @Column(name = "extra_days", nullable = false)
  private int extraDays;

  @Column(name = "fee", nullable = false)
  private int fee;

  @Column(name = "extended_on", nullable = false)
  private LocalDate extendedOn;

  public Long getId() {
    return id;
  }

  public Booking getBooking() {
    return booking;
  }

  public void setBooking(Booking booking) {
    this.booking = booking;
  }

  public LocalDate getOldEndDate() {
    return oldEndDate;
  }

  public void setOldEndDate(LocalDate oldEndDate) {
    this.oldEndDate = oldEndDate;
  }

  public LocalDate getNewEndDate() {
    return newEndDate;
  }

  public void setNewEndDate(LocalDate newEndDate) {
    this.newEndDate = newEndDate;
  }

  public int getExtraDays() {
    return extraDays;
  }

  public void setExtraDays(int extraDays) {
    this.extraDays = extraDays;
  }

  public int getFee() {
    return fee;
  }

  public void setFee(int fee) {
    this.fee = fee;
  }

  public LocalDate getExtendedOn() {
    return extendedOn;
  }

  public void setExtendedOn(LocalDate extendedOn) {
    this.extendedOn = extendedOn;
  }
}
