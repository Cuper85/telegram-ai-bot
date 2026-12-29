package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BotUser;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

import static com.cuper.telegramaibot.entity.BookingDraft.BookingStep.*;

@Service
public class BookingConversationHandler {
    private final BookingDraftService drafts;
    private final BookingRequestService requests;
    private final Clock clock;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
            .withResolverStyle(ResolverStyle.STRICT);

    public BookingConversationHandler(BookingDraftService drafts, BookingRequestService requests, Clock clock) {
        this.drafts = drafts;
        this.requests = requests;
        this.clock = clock;
    }

    public String start(BotUser user) {
        return prompt(drafts.getOrCreate(user));
    }

    private String prompt(BookingDraft draft) {
        return switch (draft.getCurrentStep()) {
            case NAME -> "Для заявки нужны имя и телефон. Их увидит администратор студии. "
                    + "Прервать заполнение можно командой /cancel.\n\nКак вас зовут?";
            case PHONE -> "Напишите номер телефона для связи.";
            case SERVICE -> "Выберите услугу по номеру или названию.\n\n" + SalonCatalog.menu();
            case DATE -> "На какую дату хотите записаться? Напишите ДД.ММ.ГГГГ или выберите день.";
            case TIME -> "Во сколько вам удобно? Укажите ЧЧ:ММ с 10:00 до 21:00. "
                    + "Это пожелание по времени, доступность проверит администратор.";
            case CONFIRMATION -> """
                    Проверьте данные заявки

                    👤 %s
                    📞 %s
                    💅 %s
                    📅 %s в %s

                    Отправить администратору? Выберите «Да» или «Нет»."""
                    .formatted(draft.getClientName(), draft.getPhone(), draft.getService(),
                            draft.getDesiredDate().format(DATE_FORMAT), draft.getDesiredTime());
        };
    }

    private String move(BookingDraft draft, BookingDraft.BookingStep step) {
        draft.setCurrentStep(step);
        drafts.save(draft);
        return prompt(draft);
    }

    public String handle(BookingDraft d, String text) {
        String answer = text.strip();
        if (answer.equalsIgnoreCase("Назад") || answer.equals("/back")) {
            return move(d, switch (d.getCurrentStep()) {
                case NAME, PHONE -> NAME;
                case SERVICE -> PHONE;
                case DATE -> SERVICE;
                case TIME -> DATE;
                case CONFIRMATION -> TIME;
            });
        }
        LocalDateTime now = LocalDateTime.now(clock);
        switch (d.getCurrentStep()) {
            case NAME:
                if (!answer.matches("[\\p{L}][\\p{L} .’'\\-]{1,99}")) {
                    return "Укажите имя длиной от 2 до 100 символов.";
                }
                d.setClientName(answer);
                return move(d, PHONE);
            case PHONE:
                String phone = answer.replaceAll("[ ()-]", "");
                if (!phone.matches("\\+?\\d{7,15}")) return "Пожалуйста, проверьте номер телефона.";
                d.setPhone(phone);
                return move(d, SERVICE);
            case SERVICE:
                String service = SalonCatalog.parse(answer);
                if (service == null) return prompt(d);
                d.setService(service);
                return move(d, DATE);
            case DATE:
                LocalDate date;
                try {
                    date = switch (answer) {
                        case "Сегодня" -> now.toLocalDate();
                        case "Завтра" -> now.toLocalDate().plusDays(1);
                        default -> LocalDate.parse(answer, DATE_FORMAT);
                    };
                } catch (DateTimeParseException e) {
                    return "Проверьте дату. Нужна существующая дата в формате ДД.ММ.ГГГГ.";
                }
                if (date.isBefore(now.toLocalDate())) return "Эта дата уже прошла. Выберите другую.";
                d.setDesiredDate(date);
                return move(d, TIME);
            case TIME:
                LocalTime time;
                try {
                    time = LocalTime.parse(answer, TIME_FORMAT);
                } catch (DateTimeParseException e) {
                    return "Напишите время в формате ЧЧ:ММ.";
                }
                if (time.isBefore(LocalTime.of(10, 0)) || time.isAfter(LocalTime.of(21, 0))) {
                    return "Студия работает с 10:00 до 21:00. Выберите время в этом диапазоне.";
                }
                if (!d.getDesiredDate().atTime(time).isAfter(now)) {
                    return "Это время прошло.\n" + move(d, DATE);
                }
                d.setDesiredTime(time);
                return move(d, CONFIRMATION);
            case CONFIRMATION:
                if (answer.equalsIgnoreCase("нет")) {
                    drafts.deleteByUser(d.getUser());
                    return "Заявка отменена. Данные анкеты удалены.";
                }
                if (!answer.equalsIgnoreCase("да")) return "Ответьте «Да», «Нет» или нажмите «Назад».";
                if (!d.getDesiredDate().atTime(d.getDesiredTime()).isAfter(now)) {
                    return "Это время уже прошло.\n" + move(d, DATE);
                }
                Long id = requests.createRequest(d);
                drafts.deleteByUser(d.getUser());
                return "Заявка №" + id + " сохранена. Время ещё не подтверждено. "
                        + "Сообщу о решении администратора здесь.";
            default:
                throw new IllegalStateException("Unexpected booking step");
        }
    }
}
