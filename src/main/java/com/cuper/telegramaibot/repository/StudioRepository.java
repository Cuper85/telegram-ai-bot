package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.Studio;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;

public interface StudioRepository extends JpaRepository<Studio, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Studio> findLockedById(Long id);
}
