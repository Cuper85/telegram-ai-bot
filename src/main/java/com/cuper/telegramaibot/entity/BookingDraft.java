package com.cuper.telegramaibot.entity;

import com.cuper.telegramaibot.booking.BookingMode;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "booking_drafts")
public class BookingDraft {

    public enum BookingStep {
        NAME,
        PHONE,
        SERVICE,
        DATE,
        TIME,
        CONFIRMATION
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private BotUser user;

    private String specialist;
    private LocalDate calendarStart;
    private Long originalId;

    public String getSpecialist() { return specialist; }
    public void setSpecialist(String name) { specialist = name; }
    public Long getOriginalId() { return originalId; }
    public void setOriginalId(Long id) { originalId = id; }
    public LocalDate getCalendarStart() { return calendarStart; }
    public void setCalendarStart(LocalDate date) { calendarStart = date; }

    private String clientName;

    private String phone;

    private String service;

    private LocalDate desiredDate;

    private LocalTime desiredTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStep currentStep;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingMode bookingMode;

    public BookingDraft() {
        this.createdAt = LocalDateTime.now();
        this.currentStep = BookingStep.NAME;
    }

    // Геттеры и сеттеры
    public Long getId() {
        return id;
    }

    public BotUser getUser() {
        return user;
    }

    public void setUser(BotUser user) {
        this.user = user;
    }

    public String getClientName() {
        return clientName;
    }

    public void setClientName(String clientName) {
        this.clientName = clientName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getService() {
        return service;
    }

    public void setService(String service) {
        this.service = service;
    }

    public LocalDate getDesiredDate() {
        return desiredDate;
    }

    public void setDesiredDate(LocalDate desiredDate) {
        this.desiredDate = desiredDate;
    }

    public LocalTime getDesiredTime() {
        return desiredTime;
    }

    public void setDesiredTime(LocalTime desiredTime) {
        this.desiredTime = desiredTime;
    }

    public BookingStep getCurrentStep() {
        return currentStep;
    }

    public void setCurrentStep(BookingStep currentStep) {
        this.currentStep = currentStep;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public BookingMode getBookingMode() {
        return bookingMode;
    }

    public void setBookingMode(BookingMode bookingMode) {
        this.bookingMode = bookingMode;
    }
}
