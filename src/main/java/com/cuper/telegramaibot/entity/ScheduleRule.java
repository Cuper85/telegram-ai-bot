package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "salon_rules", indexes = @Index(columnList = "staff,first_day,last_day"))
public class ScheduleRule {
    public enum Kind { SHIFT, VACATION, SICK, OFF, LUNCH, BUFFER }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public String staff;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Kind kind;
    @Column(name = "first_day", nullable = false) public LocalDate first;
    @Column(name = "last_day", nullable = false) public LocalDate last;
    @Column(name = "start_time") public LocalTime start;
    @Column(name = "end_time") public LocalTime end;

    public boolean applies(String name, LocalDate day) {
        return staff.equals(name) && !day.isBefore(first) && !day.isAfter(last);
    }
    public boolean absence() { return kind == Kind.VACATION || kind == Kind.SICK || kind == Kind.OFF; }
    public boolean pause() { return kind == Kind.LUNCH || kind == Kind.BUFFER; }
}
