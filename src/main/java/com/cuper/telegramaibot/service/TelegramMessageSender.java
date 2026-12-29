package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.keyboard.MainKeyboard;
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

    public void send(Long chatId, String text) {

        SendMessage message = SendMessage.builder()
                .chatId(chatId.toString())
                .text(text)
                .replyMarkup(mainKeyboard.create())
                .build();

        send(message);
    }

    public void send(SendMessage message) {

        try {
            telegramClient.execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}



