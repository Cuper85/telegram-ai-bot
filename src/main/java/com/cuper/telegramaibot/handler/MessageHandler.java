package com.cuper.telegramaibot.handler;

import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.entity.ChatMessage;
import com.cuper.telegramaibot.service.AIService;
import com.cuper.telegramaibot.service.BookingConversationHandler;
import com.cuper.telegramaibot.service.BookingDraftService;
import com.cuper.telegramaibot.service.ChatMessageService;
import com.cuper.telegramaibot.service.TelegramMessageSender;
import com.cuper.telegramaibot.service.UserService;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;

import java.util.List;
import java.util.Locale;

@Service
public class MessageHandler {

    private final CommandHandler commandHandler;
    private final AIService aiService;
    private final TelegramMessageSender telegramMessageSender;
    private final UserService userService;
    private final ChatMessageService chatMessageService;
    private final BookingDraftService bookingDraftService;
    private final BookingConversationHandler bookingConversationHandler;


    public MessageHandler(
            CommandHandler commandHandler,
            AIService aiService,
            TelegramMessageSender telegramMessageSender,
            UserService userService,
            ChatMessageService chatMessageService,
            BookingDraftService bookingDraftService,
            BookingConversationHandler bookingConversationHandler) {
        this.commandHandler = commandHandler;
        this.aiService = aiService;
        this.telegramMessageSender = telegramMessageSender;
        this.userService = userService;
        this.chatMessageService = chatMessageService;
        this.bookingDraftService = bookingDraftService;
        this.bookingConversationHandler = bookingConversationHandler;
    }

    public void handle(Update update) {
        if (!update.hasMessage()) {
            return;
        }
        if (!update.getMessage().hasText()) {
            return;
        }

        String text = update.getMessage().getText();
        Long chatId = update.getMessage().getChatId();

        User tgUser = update.getMessage().getFrom();

        BotUser currentUser = userService.registerOrUpdateUser(
                tgUser.getId(),
                tgUser.getUserName(),
                tgUser.getFirstName(),
                tgUser.getLastName(),
                tgUser.getLanguageCode()
        );

        String answer;

        // 1. Сначала обрабатываем команды
        if (commandHandler.isCommand(text)) {
            answer = commandHandler.handle(update);
            // Команды не сохраняем в историю диалога
            telegramMessageSender.send(chatId, answer);
            return;
        }

        // 2. Сохраняем сообщение пользователя
        chatMessageService.save(currentUser, ChatMessage.MessageRole.USER, text);

        // 3. Проверяем, есть ли активная заявка
        if (bookingDraftService.findByUser(currentUser) != null) {

            answer = bookingConversationHandler.handle(currentUser, text);

        }
        // 4. Проверяем явное желание записаться
        else if (isBookingIntent(text)) {

            answer = bookingConversationHandler.start(currentUser);

        }
        // 5. Если заявки нет — обращаемся к Gemini
        else {
            List<ChatMessage> history = chatMessageService.getHistory(currentUser);

            answer = aiService.ask(history);
        }

        // 6. Отправляем ответ пользователю
        telegramMessageSender.send(chatId, answer);

        // 7. Сохраняем ответ ассистента
        chatMessageService.save(currentUser, ChatMessage.MessageRole.ASSISTANT, answer
        );
    }

    private boolean isBookingIntent(String text) {

        String normalized = text.toLowerCase(Locale.ROOT).trim();

        return normalized.contains("хочу записаться")
                || normalized.contains("запишите меня")
                || normalized.contains("давайте запишемся")
                || normalized.contains("оформить запись")
                || normalized.contains("хочу оформить запись")
                || normalized.contains("можно записаться");
    }
}
