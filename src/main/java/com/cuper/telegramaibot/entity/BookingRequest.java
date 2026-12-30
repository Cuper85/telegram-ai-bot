package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import com.cuper.telegramaibot.booking.SalonCatalog;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "booking_requests", indexes = {
        @Index(columnList = "notify_at"), @Index(columnList = "desired_date,status"),
        @Index(columnList = "original_id"), @Index(columnList = "remind_at")})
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

    @Column(name = "desired_date", nullable = false)
    private LocalDate desiredDate;

    @Column(nullable = false)
    private LocalTime desiredTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Nullable for rows created before the local calendar was introduced.
    private String specialist;
    private Integer durationMinutes;
    private Integer quotedPrice;
    private Boolean quotedStartingAt;
    private Boolean cancelledByStudio;
    private Long billingId;
    private Integer discountRub;
    private Integer finalPrice;
    private Boolean reminded;
    // null = no attendance decision, true = visited, false = no-show.
    private Boolean attended;
    private Integer rewardRate;
    private Integer redeemed;
    private Integer rating;
    @Column(length = 800) private String feedback;

    public Boolean getAttended() { return attended; }
    public Integer getRating() { return rating; }
    public String getFeedback() { return feedback; }
    public int rewardRate() { return rewardRate == null ? 0 : rewardRate; }
    public int redeemed() { return redeemed == null ? 0 : redeemed; }
    public void setRedeemed(int points) { redeemed = points; }
    public void finishVisit(boolean came, int rate) {
        attended = came;
        rewardRate = came ? rate : 0;
        if (!came) redeemed = 0;
    }
    public void review(int stars, String comment) {
        rating = stars;
        feedback = comment;
    }

    public long account() { return billingId == null ? id : billingId; }
    public int discount() { return discountRub == null ? 0 : discountRub; }
    public Integer price() { return finalPrice == null ? quotedPrice : finalPrice; }
    public void setTerms(int price, int discount) { finalPrice = price; discountRub = discount; }
    public void carryTerms(BookingRequest source) {
        billingId = source.account();
        redeemed = source.redeemed;
        discountRub = source.discountRub;
        finalPrice = source.finalPrice;
    }
    public boolean wasReminded() { return Boolean.TRUE.equals(reminded); }
    public void finishReminder() { remindAt = null; reminded = true; }

    public void planReminder(int minutes, java.time.Clock clock) {
        remindAt = null;
        if (minutes <= 0 || wasReminded() || user.getTelegramId() == null) return;
        var due = start().atZone(clock.getZone()).toInstant().minusSeconds(minutes * 60L);
        if (due.isAfter(clock.instant())) remindAt = due;
    }

    public void quote(Offering service) {
        durationMinutes = service.getMinutes();
        quotedPrice = service.getPrice();
        quotedStartingAt = service.isStartingAt();
    }

    public void preserveQuote(BookingRequest source) {
        durationMinutes = source.duration();
        quotedPrice = source.quotedPrice;
        quotedStartingAt = source.quotedStartingAt;
    }

    public boolean isQuotedStartingAt() { return Boolean.TRUE.equals(quotedStartingAt); }
    public Integer getQuotedPrice() { return quotedPrice; }
    public boolean isCancelledByStudio() { return Boolean.TRUE.equals(cancelledByStudio); }

    public void cancelByStudio() {
        status = BookingStatus.CANCELLED;
        cancelledByStudio = true;
        remindAt = null;
    }

    @Column(name = "original_id")
    private Long originalId;
    private Long replacedBy;
    private Boolean withdrawn;
    @Column(name = "remind_at")
    private Instant remindAt;

    public String getSpecialist() { return specialist; }
    public String specialistLabel() { return specialist == null ? SalonCatalog.ANYONE : specialist; }
    public void setSpecialist(String name) { specialist = name; }
    public int duration() { return durationMinutes == null ? SalonCatalog.duration(service) : durationMinutes; }
    public Long getOriginalId() { return originalId; }
    public void setOriginalId(Long id) { originalId = id; }
    public Long getReplacedBy() { return replacedBy; }
    public boolean isDeclined() {
        return status == BookingStatus.CANCELLED && !isWithdrawn() && !isCancelledByStudio() && replacedBy == null;
    }

    public boolean isWithdrawn() { return Boolean.TRUE.equals(withdrawn); }
    public Instant getRemindAt() { return remindAt; }
    public void setRemindAt(Instant time) { remindAt = time; }
    public LocalDateTime start() { return desiredDate.atTime(desiredTime); }

    public void replaceWith(Long replacement) {
        replacedBy = replacement;
        status = BookingStatus.CANCELLED;
        notifyAt = null;
        remindAt = null;
    }

    public void withdraw(Instant now) {
        withdrawn = true;
        status = BookingStatus.CANCELLED;
        remindAt = null;
        queueNotification(now);
    }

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
        this.durationMinutes = SalonCatalog.duration(service);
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
