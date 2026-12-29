package com.cuper.telegramaibot.service;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

@Service
public class TelegramMessageSender {

    private final TelegramClient telegramClient;

    public TelegramMessageSender(TelegramClient telegramClient) {
        this.telegramClient = telegramClient;
    }

    public boolean send(Long chatId, String text) {
        // A delayed decision must not replace the keyboard of a newer draft.
        return send(SendMessage.builder().chatId(chatId.toString()).text(text).build());
    }

    public boolean send(Long chatId, String text, ReplyKeyboardMarkup keyboard) {

        SendMessage message = SendMessage.builder()
                .chatId(chatId.toString())
                .text(text)
                .replyMarkup(keyboard)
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



