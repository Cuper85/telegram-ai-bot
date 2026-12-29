package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "processed_updates", indexes = @Index(columnList = "received_at"))
public class ProcessedUpdate {
    @Id
    private String updateKey;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected ProcessedUpdate() {}

    public ProcessedUpdate(String updateKey, Instant receivedAt) {
        this.updateKey = updateKey;
        this.receivedAt = receivedAt;
    }
}
