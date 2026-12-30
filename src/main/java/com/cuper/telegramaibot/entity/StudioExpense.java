package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;

@Entity
@Table(name="studio_expenses")
public class StudioExpense {
    public enum Category { RENT, SUPPLIES, TAX, MARKETING, UTILITIES, OTHER }
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public java.time.LocalDate incurred;
    @Column(nullable=false) public int amount;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=24) public Category category;
    public String memo;
    @Column(nullable=false) public boolean voided;
}
