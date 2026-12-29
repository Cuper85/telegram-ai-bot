package com.cuper.telegramaibot.keyboard;

import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;

import java.util.List;


@Component
public class MainKeyboard {

    public ReplyKeyboardMarkup create() {

        KeyboardRow firstRow = new KeyboardRow();
        firstRow.add("💬 Новый диалог");
        firstRow.add("ℹ️ Помощь");

        KeyboardRow secondRow = new KeyboardRow();
        secondRow.add("👤 Профиль");
        secondRow.add("💳 Купить");

        ReplyKeyboardMarkup keyboard = ReplyKeyboardMarkup.builder()
                .keyboard(List.of(firstRow, secondRow))
                .resizeKeyboard(true)
                .oneTimeKeyboard(false)
                .isPersistent(true)
                .build();

        return keyboard;
    }
}
