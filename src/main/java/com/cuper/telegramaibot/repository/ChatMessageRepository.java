package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.ChatMessage;
import com.cuper.telegramaibot.entity.BotUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findTop12ByUserAndAiContextTrueOrderByIdDesc(BotUser user);

    void deleteByUser(BotUser user);
}
