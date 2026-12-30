package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "salon_waitlist", indexes = @Index(columnList = "state,send_at"))
public class WaitEntry {
    public enum State { WAITING, OFFERED, BOOKED, CLOSED }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "user_id") public BotUser user;
    public String name;
    public String phone;
    public String staff;
    @Column(nullable = false) public String service;
    @Column(name = "first_day") public LocalDate first;
    @Column(name = "last_day") public LocalDate last;
    @Column(name = "start_time") public LocalTime start;
    @Column(name = "end_time") public LocalTime end;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public State state = State.WAITING;
    public Long sourceId;
    public LocalDateTime offered;
    public String offeredStaff;
    public Integer price;
    public boolean startingAt;
    public Integer minutes;
    @Column(name = "send_at") public Instant sendAt;
    public Long visitId;

    public void clear(State next) {
        state = next;
        sourceId = null;
        offered = null;
        offeredStaff = null;
        sendAt = null;
    }
}
