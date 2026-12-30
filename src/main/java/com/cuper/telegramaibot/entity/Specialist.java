package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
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
}
