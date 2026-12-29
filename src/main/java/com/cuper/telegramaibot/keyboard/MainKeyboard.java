package com.cuper.telegramaibot.keyboard;

import com.cuper.telegramaibot.entity.BookingDraft.BookingStep;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import java.util.ArrayList;
import java.util.List;

@Component
public class MainKeyboard {
    private KeyboardRow row(String... labels) {
        var row = new KeyboardRow();
        for (String label : labels) row.add(label);
        return row;
    }

    public ReplyKeyboardMarkup create(BookingStep step) {
        List<KeyboardRow> rows = new ArrayList<>();
        if (step == null) {
            rows.add(row("Записаться", "Услуги и цены"));
            rows.add(row("Мои заявки", "💬 Новый диалог"));
        } else {
            switch (step) {
                case SERVICE -> rows.add(row("1", "2", "3", "4", "5"));
                case DATE -> rows.add(row("Сегодня", "Завтра"));
                case TIME -> rows.add(row("10:00", "13:00", "16:00", "18:00"));
                case CONFIRMATION -> rows.add(row("Да", "Нет"));
                default -> {}
            }
            rows.add(step == BookingStep.NAME ? row("Отменить") : row("Назад", "Отменить"));
        }
        return ReplyKeyboardMarkup.builder().keyboard(rows).resizeKeyboard(true).isPersistent(true).build();
    }
}
