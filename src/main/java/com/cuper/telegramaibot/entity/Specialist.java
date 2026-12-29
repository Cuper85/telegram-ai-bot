package com.cuper.telegramaibot.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "salon_specialists")
public class Specialist {
    @Id
    private String name;

    protected Specialist() {}
    public Specialist(String name) { this.name = name; }
    public String getName() { return name; }
}
