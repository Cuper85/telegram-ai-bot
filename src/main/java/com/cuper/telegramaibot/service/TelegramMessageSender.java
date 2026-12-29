package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.keyboard.MainKeyboard;
import com.cuper.telegramaibot.entity.BookingDraft.BookingStep;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

@Service
public class TelegramMessageSender {

    private final TelegramClient telegramClient;
    private final MainKeyboard mainKeyboard;

    public TelegramMessageSender(TelegramClient telegramClient, MainKeyboard mainKeyboard) {
        this.telegramClient = telegramClient;
        this.mainKeyboard = mainKeyboard;
    }

    public boolean send(Long chatId, String text) {
        // A delayed decision must not replace the keyboard of a newer draft.
        return send(SendMessage.builder().chatId(chatId.toString()).text(text).build());
    }

    public boolean send(Long chatId, String text, BookingStep step) {

        SendMessage message = SendMessage.builder()
                .chatId(chatId.toString())
                .text(text)
                .replyMarkup(mainKeyboard.create(step))
                .build();

        return send(message);
    }

    public boolean send(SendMessage message) {

        try {
            telegramClient.execute(message);
            return true;
        } catch (TelegramApiException e) {
            return false;
        }
    }
}



