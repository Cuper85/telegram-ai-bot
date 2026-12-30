package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "salon_payments", indexes = @Index(columnList = "account_id"))
public class Payment {
    public enum Method { CASH, CARD, TRANSFER }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "account_id", nullable = false) public long account;
    @Column(nullable = false) public long visitId;
    @Column(nullable = false) public Instant recorded;
    @Column(nullable = false) public int amount;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Method method;
}
