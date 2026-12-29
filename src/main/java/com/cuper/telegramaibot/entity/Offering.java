package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import java.util.List;

@Entity
@Table(name = "salon_offerings")
public class Offering {
    @Id private Long id;
    @Column(nullable = false, unique = true)
    private String name;
    private int minutes;
    private int price;
    private boolean startingAt;
    private boolean active;
    @Column(length = 4096)
    private String assigned;

    protected Offering() {}
    public Offering(long id, String name) {
        this.id = id;
        this.name = name;
    }
    public void configure(int price, int minutes, boolean startingAt, boolean active, List<String> staff) {
        this.price = price;
        this.minutes = minutes;
        this.startingAt = startingAt;
        this.active = active;
        this.assigned = String.join("\n", staff);
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public int getMinutes() { return minutes; }
    public int getPrice() { return price; }
    public boolean isStartingAt() { return startingAt; }
    public boolean isActive() { return active; }
    public List<String> getStaff() { return assigned.isEmpty() ? List.of() : List.of(assigned.split("\n")); }
}
