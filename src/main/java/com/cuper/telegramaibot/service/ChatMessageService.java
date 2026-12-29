package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.ChatMessage;
import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.repository.ChatMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ChatMessageService {

    private final ChatMessageRepository chatMessageRepository;

    public ChatMessageService(ChatMessageRepository chatMessageRepository) {
        this.chatMessageRepository = chatMessageRepository;
    }

    public ChatMessage save(BotUser user, ChatMessage.MessageRole role, String text) {

        ChatMessage message = new ChatMessage(user, role, text);

        return chatMessageRepository.save(message);
    }

    public List<ChatMessage> getHistory(BotUser user) {

        return chatMessageRepository.findByUserOrderByCreatedAtAsc(user);
    }

    @Transactional
    public void clearHistory(BotUser user) {
        chatMessageRepository.deleteByUser(user);
    }
}
