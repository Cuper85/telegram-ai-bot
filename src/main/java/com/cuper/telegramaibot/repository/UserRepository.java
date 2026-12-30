package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.BotUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<BotUser, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<BotUser> findLockedById(Long id);
    java.util.List<BotUser> findByCrmConsentTrueAndTelegramIdNotNull();

    Optional<BotUser> findByTelegramId(Long telegramId);
}
