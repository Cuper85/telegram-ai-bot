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

        // A configurable catalogue may exceed Telegram's message limit. Keep its keyboard on the last part.
        while (text.length() > 4096) {
            int cut = text.lastIndexOf('\n', 4095) + 1;
            if (cut == 0) cut = Character.isHighSurrogate(text.charAt(4095)) ? 4095 : 4096;
            if (!send(chatId, text.substring(0, cut))) return false;
            text = text.substring(cut);
        }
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



