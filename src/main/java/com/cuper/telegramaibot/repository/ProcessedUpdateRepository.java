package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.ProcessedUpdate;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface ProcessedUpdateRepository extends JpaRepository<ProcessedUpdate, String> {
    @Transactional
    @Modifying
    @Query("delete from ProcessedUpdate p where p.receivedAt < ?1")
    void purgeBefore(Instant cutoff);
}
