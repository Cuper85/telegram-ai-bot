package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "booking_requests", indexes = @Index(columnList = "notify_at"))
public class BookingRequest {

    public enum BookingStatus {NEW, WAITING_CONFIRMATION, CONFIRMED, CANCELLED}

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private BotUser user;

    @Column(nullable = false, length = 100)
    private String clientName;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(nullable = false, length = 150)
    private String service;

    @Column(nullable = false)
    private LocalDate desiredDate;

    @Column(nullable = false)
    private LocalTime desiredTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // A null deadline means no notification is pending (including pre-upgrade rows).
    @Column(name = "notify_at")
    private Instant notifyAt;
    private Integer attempts;

    public void queueNotification(Instant now) {
        notifyAt = now;
        attempts = 0;
    }

    public boolean claim(Instant now) {
        if (notifyAt == null || notifyAt.isAfter(now)) return false;
        attempts++;
        notifyAt = now.plusSeconds(120);
        return true;
    }

    public int getAttempts() { return attempts == null ? 0 : attempts; }
    public Instant getNotifyAt() { return notifyAt; }

    public void finishAttempt(Instant now, boolean sent) {
        notifyAt = sent ? null : now.plusSeconds(Math.min(3600L, 15L << Math.min(8, attempts - 1)));
    }

    public BookingRequest() {
        this.createdAt = LocalDateTime.now();
        this.status = BookingStatus.NEW;
    }

    public BookingRequest(BotUser user, String clientName, String phone, String service, LocalDate desiredDate, LocalTime desiredTime) {
        this();

        this.user = user;
        this.clientName = clientName;
        this.phone = phone;
        this.service = service;
        this.desiredDate = desiredDate;
        this.desiredTime = desiredTime;
    }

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

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
