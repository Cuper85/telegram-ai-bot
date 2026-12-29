package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.BotUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<BotUser, Long> {

    Optional<BotUser> findByTelegramId(Long telegramId);
}
