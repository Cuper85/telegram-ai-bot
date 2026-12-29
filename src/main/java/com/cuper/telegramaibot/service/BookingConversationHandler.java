package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BotUser;
import org.springframework.stereotype.Service;

import com.cuper.telegramaibot.keyboard.MainKeyboard;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

import static com.cuper.telegramaibot.entity.BookingDraft.BookingStep.*;

@Service
public class BookingConversationHandler {
    private final StudioCatalog catalog;
    private final BookingDraftService drafts;
    private final BookingRequestService requests;
    private final Clock clock;
    private final AppointmentSchedule schedule;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
            .withResolverStyle(ResolverStyle.STRICT);

    public BookingConversationHandler(BookingDraftService drafts, BookingRequestService requests, Clock clock,
                                      AppointmentSchedule schedule, StudioCatalog catalog) {
        this.catalog = catalog;
        this.drafts = drafts;
        this.requests = requests;
        this.clock = clock;
        this.schedule = schedule;
    }

    public String start(BotUser user) {
        return prompt(drafts.getOrCreate(user));
    }

    private String prompt(BookingDraft draft) {
        return switch (draft.getCurrentStep()) {
            case NAME -> "Для заявки нужны имя и телефон. Их увидит администратор студии. "
                    + "Прервать заполнение можно командой /cancel.\n\nКак вас зовут?";
            case PHONE -> "Напишите номер телефона для связи.";
            case SERVICE -> "Выберите услугу по номеру или названию.\n\n" + catalog.menu();
            case DATE -> {
                var week = MainKeyboard.startOfPage(draft, LocalDate.now(clock));
                yield draft.getService() + " · " + schedule.duration(draft) + " мин\n"
                        + "Мастер — " + (draft.getSpecialist() == null ? SalonCatalog.ANYONE : draft.getSpecialist())
                        + "\n\nВыберите мастера или сразу день. Можно написать дату в формате ДД.ММ.ГГГГ."
                        + "\n" + week.format(DATE_FORMAT) + " — " + week.plusDays(6).format(DATE_FORMAT);
            }
            case TIME -> draft.getDesiredDate().format(DATE_FORMAT) + " · "
                    + (draft.getSpecialist() == null ? SalonCatalog.ANYONE : draft.getSpecialist())
                    + "\n" + (schedule.suggestions(draft).isEmpty()
                    ? "Время на этот день закончилось. Нажмите «Назад» и выберите другой день."
                    : "Выберите время или напишите ЧЧ:ММ. Визит подтвердит администратор.");
            case CONFIRMATION -> """
                    Проверьте данные заявки

                    👤 %s
                    📞 %s
                    💅 %s
                    Мастер — %s
                    📅 %s в %s

                    Отправить администратору? Выберите «Да» или «Нет»."""
                    .formatted(draft.getClientName(), draft.getPhone(), draft.getService(),
                            draft.getSpecialist() == null ? SalonCatalog.ANYONE : draft.getSpecialist(),
                            draft.getDesiredDate().format(DATE_FORMAT), draft.getDesiredTime())
                    + (draft.getOriginalId() == null ? "" : "\nДо подтверждения действует прежняя запись.");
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
                case DATE -> d.getOriginalId() == null ? SERVICE : DATE;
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
                String service = catalog.parse(answer);
                if (service == null) return prompt(d);
                d.setService(service);
                var options = catalog.qualified(service);
                d.setSpecialist(options.size() == 1 ? options.getFirst() : null);
                d.setCalendarStart(now.toLocalDate());
                return move(d, DATE);
            case DATE:
                LocalDate today = now.toLocalDate();
                var start = MainKeyboard.startOfPage(d, today);
                if (answer.equals("Неделя →") || answer.equals("← Неделя")) {
                    var next = start.plusWeeks(answer.equals("Неделя →") ? 1 : -1);
                    d.setCalendarStart(next.isBefore(today) ? today : next);
                    return move(d, DATE);
                }
                if (SalonCatalog.ANYONE.equalsIgnoreCase(answer)) {
                    d.setSpecialist(null);
                    return move(d, DATE);
                }
                for (String name : catalog.qualified(d.getService())) {
                    if (name.equalsIgnoreCase(answer)) {
                        d.setSpecialist(name);
                        return move(d, DATE);
                    }
                }
                for (int i = 0; i < 7; i++) {
                    var candidate = start.plusDays(i);
                    if (MainKeyboard.dayLabel(candidate).equalsIgnoreCase(answer)) {
                        answer = candidate.format(DATE_FORMAT);
                        break;
                    }
                }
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
                if (!schedule.canRequest(d, time)) {
                    return "Визит пересекается с другой записью или закончится после закрытия. Выберите другое время.";
                }
                d.setDesiredTime(time);
                return move(d, CONFIRMATION);
            case CONFIRMATION:
                if (answer.equalsIgnoreCase("нет")) {
                    drafts.deleteByUser(d.getUser());
                    return d.getOriginalId() == null ? "Заявка отменена. Данные анкеты удалены."
                            : "Перенос отменён. Прежняя запись сохранена.";
                }
                if (!answer.equalsIgnoreCase("да")) return "Ответьте «Да», «Нет» или нажмите «Назад».";
                if (!d.getDesiredDate().atTime(d.getDesiredTime()).isAfter(now)) {
                    return "Это время уже прошло.\n" + move(d, DATE);
                }
                if (!schedule.canRequest(d, d.getDesiredTime())) {
                    return "Время уже занято.\n" + move(d, TIME);
                }
                var submission = requests.createRequest(d);
                drafts.deleteByUser(d.getUser());
                if (submission.error() != null) return submission.error();
                if (d.getOriginalId() != null) {
                    return "Запрос на перенос №" + submission.id() + " сохранён. До подтверждения действует прежняя запись.";
                }
                return "Заявка №" + submission.id() + " сохранена. Время ещё не подтверждено. "
                        + "Сообщу о решении администратора здесь.";
            default:
                throw new IllegalStateException("Unexpected booking step");
        }
    }
}
