package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;

@Entity
@Table(name="staff_events")
public class StaffEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public java.time.Instant occurred;
    @Column(nullable=false) public String actor;
    @Column(nullable=false) public String positionName;
    @Column(nullable=false) public String operation;
    @Column(nullable=false) public String subject;
}
