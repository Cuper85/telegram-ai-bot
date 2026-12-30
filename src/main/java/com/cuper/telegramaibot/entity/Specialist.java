package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "salon_specialists")
public class Specialist {
    @Id private String name;
    private String weekly;
    private Boolean enabled;

    protected Specialist() {}
    public Specialist(String name) { this.name = name; }
    public String getName() { return name; }
    public boolean isActive() { return !Boolean.FALSE.equals(enabled); }
    public List<String> getWeek() {
        return weekly == null ? Collections.nCopies(7, "10:00-21:00") : List.of(weekly.split(","));
    }
    public void configure(boolean active, List<String> week) {
        enabled = active;
        weekly = String.join(",", week);
    }
    public Optional<LocalTime> shiftStart(LocalDate date) {
        var interval = getWeek().get(date.getDayOfWeek().getValue() - 1);
        if (!isActive() || interval.equals("-")) return Optional.empty();
        return Optional.of(LocalTime.parse(interval.substring(0, 5)));
    }

    public boolean works(LocalDateTime start, int minutes) {
        if (!isActive()) return false;
        var interval = getWeek().get(start.getDayOfWeek().getValue() - 1);
        if (interval.equals("-")) return false;
        var parts = interval.split("-");
        return !start.toLocalTime().isBefore(LocalTime.parse(parts[0]))
                && !start.plusMinutes(minutes).isAfter(start.toLocalDate().atTime(LocalTime.parse(parts[1])));
    }
}
