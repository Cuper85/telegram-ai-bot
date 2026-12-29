package com.cuper.telegramaibot.keyboard;

import com.cuper.telegramaibot.service.StudioCatalog;
import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.service.AppointmentSchedule;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

@Component
public class MainKeyboard {
    private final StudioCatalog catalog;
    private final AppointmentSchedule schedule;
    private final Clock clock;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EE dd.MM", Locale.forLanguageTag("ru"));

    public MainKeyboard(AppointmentSchedule schedule, Clock clock, StudioCatalog catalog) {
        this.catalog = catalog;
        this.schedule = schedule;
        this.clock = clock;
    }

    public static KeyboardRow row(String... labels) {
        var row = new KeyboardRow();
        for (String label : labels) row.add(label);
        return row;
    }

    public static ReplyKeyboardMarkup markup(List<KeyboardRow> rows) {
        return ReplyKeyboardMarkup.builder().keyboard(rows).resizeKeyboard(true).isPersistent(true).build();
    }

    public static LocalDate startOfPage(BookingDraft draft, LocalDate today) {
        var page = draft.getCalendarStart();
        return page == null || page.plusDays(6).isBefore(today) ? today : page;
    }

    public static String dayLabel(LocalDate date) { return DAY.format(date); }

    private static void grid(List<KeyboardRow> rows, List<String> labels, int columns) {
        for (int i = 0; i < labels.size(); i += columns) {
            rows.add(row(labels.subList(i, Math.min(i + columns, labels.size())).toArray(String[]::new)));
        }
    }

    private void calendar(List<KeyboardRow> rows, BookingDraft draft) {
        var today = LocalDate.now(clock);
        var start = startOfPage(draft, today);
        var staff = new ArrayList<>(catalog.qualified(draft.getService()));
        if (staff.size() > 1) staff.add(SalonCatalog.ANYONE);
        grid(rows, staff, 2);
        grid(rows, IntStream.range(0, 7).mapToObj(start::plusDays)
                .filter(day -> !day.isBefore(today)).map(MainKeyboard::dayLabel).toList(), 4);
        if (start.isAfter(today)) rows.add(row("← Неделя", "Сегодня", "Неделя →"));
        else rows.add(row("Сегодня", "Завтра", "Неделя →"));
    }

    public ReplyKeyboardMarkup create(BookingDraft draft) {
        List<KeyboardRow> rows = new ArrayList<>();
        if (draft == null) {
            rows.add(row("Записаться", "Услуги и цены"));
            rows.add(row("Мои заявки", "💬 Новый диалог"));
        } else {
            switch (draft.getCurrentStep()) {
                case SERVICE -> grid(rows, catalog.bookable().stream().map(o -> o.getId().toString()).toList(), 5);
                case DATE -> calendar(rows, draft);
                case TIME -> grid(rows, schedule.suggestions(draft).stream().map(Object::toString).toList(), 4);
                case CONFIRMATION -> rows.add(row("Да", "Нет"));
                default -> {}
            }
            boolean first = draft.getCurrentStep() == BookingDraft.BookingStep.NAME
                    || draft.getOriginalId() != null && draft.getCurrentStep() == BookingDraft.BookingStep.DATE;
            rows.add(first ? row("Отменить") : row("Назад", "Отменить"));
        }
        return markup(rows);
    }
}
