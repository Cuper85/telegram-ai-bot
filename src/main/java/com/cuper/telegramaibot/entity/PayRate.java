package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;

@Entity
@Table(name="team_rates", uniqueConstraints=@UniqueConstraint(columnNames={"staff","effective"}))
public class PayRate {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public String staff;
    @Column(nullable=false) public java.time.LocalDate effective;
    @Column(nullable=false) public int fixedRub;
    @Column(nullable=false) public int percentValue;
}
