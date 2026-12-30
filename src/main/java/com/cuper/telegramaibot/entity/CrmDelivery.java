package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "crm_delivery", indexes = @Index(columnList = "client_id"))
public class CrmDelivery {
    public enum Kind { RETURN, BIRTHDAY, REVIEW }
    @Id @Column(length = 100) public String eventKey;
    @Column(nullable = false) public Long clientId;
    @Column(length = 24, nullable = false) @Enumerated(EnumType.STRING) public Kind kind;
    public Long visitId;
    public int attempts;
    public Instant sentAt;
    public Instant retryAt;
}
