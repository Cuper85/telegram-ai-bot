package com.cuper.telegramaibot.handler;

import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.entity.ChatMessage;
import com.cuper.telegramaibot.service.*;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

@Service
public class MessageHandler {
    private static final String FALLBACK = "Консультант сейчас недоступен. Можно посмотреть «Услуги и цены» "
            + "или нажать «Записаться» и оставить заявку.";
    private final DialogRouter router;
    private final AIService ai;
    private final StudioCatalog catalog;
    private final TelegramMessageSender sender;
    private final ChatMessageService history;

    public MessageHandler(DialogRouter router, AIService ai, TelegramMessageSender sender,
                          ChatMessageService history, StudioCatalog catalog) {
        this.catalog = catalog;
        this.router = router;
        this.ai = ai;
        this.sender = sender;
        this.history = history;
    }

    public void handle(Update update) {
        var message = update.getMessage();
        if (message == null || !message.hasText() || message.getFrom() == null
                || !message.isUserMessage() || !message.getFrom().getId().equals(message.getChatId())) return;
        var reply = router.route(update);
        if (reply == null) return;
        boolean consult = reply.text() == null;
        String text = consult ? consult(reply.user()) : reply.text();
        if (sender.send(message.getChatId(), text, reply.keyboard()) && consult && !FALLBACK.equals(text)) {
            history.save(reply.user(), ChatMessage.MessageRole.ASSISTANT, text);
        }
    }

    private String consult(BotUser user) {
        try {
            if (!catalog.settings().isAssistant()) return FALLBACK;
            String text = ai.ask(history.getHistory(user));
            if (text != null && !text.isBlank() && text.length() <= 4096) return text;
        } catch (RuntimeException ex) {
            LoggerFactory.getLogger(MessageHandler.class).warn("Consultation unavailable ({})",
                    ex.getClass().getSimpleName());
        }
        return FALLBACK;
    }
}
