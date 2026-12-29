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

        ChatMessage message = new ChatMessage(user, role, sanitize(text));
        message.allowAiContext();

        return chatMessageRepository.save(message);
    }

    public List<ChatMessage> getHistory(BotUser user) {

        return chatMessageRepository.findTop12ByUserAndAiContextTrueOrderByIdDesc(user).reversed();
    }

    public static String sanitize(String text) {
        String clean = text.replaceAll("(?U)\\+?(?:\\d[\\s().-]*){7,}", "[телефон] ")
                .replaceAll("(?U)\\S*@\\S+", "[контакт]").strip();
        return clean.substring(0, clean.offsetByCodePoints(0, Math.min(800, clean.codePointCount(0, clean.length()))));
    }

    @Transactional
    public void clearHistory(BotUser user) {
        chatMessageRepository.deleteByUser(user);
    }
}
