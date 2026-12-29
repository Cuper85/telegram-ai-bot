package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;

import java.util.List;

@Service
public class BookingNotificationService {

    private final TelegramMessageSender telegramMessageSender;

    @Value("${telegram.admin-chat-id}")
    private Long adminChatId;

    public BookingNotificationService(TelegramMessageSender telegramMessageSender) {
        this.telegramMessageSender = telegramMessageSender;
    }

    public void notifyAdmin(BookingRequest request) {

        System.out.println("ADMIN CHAT ID: " + adminChatId);
        System.out.println("BOOKING ID: " + request.getId());

        String messageText = """
                💅 НОВАЯ ЗАЯВКА НА ЗАПИСЬ

                👤 Клиент: %s
                📞 Телефон: %s

                💅 Услуга: %s

                📅 Дата: %s
                🕒 Время: %s

                📌 Статус: Ожидает подтверждения
                🆔 Номер заявки: %d
                """.formatted(
                request.getClientName(),
                request.getPhone(),
                request.getService(),
                request.getDesiredDate(),
                request.getDesiredTime(),
                request.getId()
        );

        InlineKeyboardRow row = new InlineKeyboardRow();

        row.add(
                InlineKeyboardButton.builder()
                        .text("✅ Подтвердить")
                        .callbackData("booking:confirm:" + request.getId())
                        .build()
        );

        row.add(
                InlineKeyboardButton.builder()
                        .text("❌ Отклонить")
                        .callbackData("booking:cancel:" + request.getId())
                        .build()
        );

        InlineKeyboardMarkup keyboard = InlineKeyboardMarkup.builder()
                .keyboard(List.of(row))
                .build();

        SendMessage message = SendMessage.builder()
                .chatId(adminChatId.toString())
                .text(messageText)
                .replyMarkup(keyboard)
                .build();

        telegramMessageSender.send(message);
    }
}
