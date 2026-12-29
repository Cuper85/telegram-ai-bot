package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BotUser;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

@Service
public class BookingConversationHandler {

    private final BookingDraftService bookingDraftService;
    private final BookingRequestService bookingRequestService;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static final List<String> SERVICES = List.of(
            "Маникюр без покрытия",
            "Маникюр с гель-лаком",
            "Снятие покрытия",
            "Укрепление ногтей",
            "Дизайн"
    );

    public BookingConversationHandler(BookingDraftService bookingDraftService, BookingRequestService bookingRequestService) {
        this.bookingDraftService = bookingDraftService;
        this.bookingRequestService = bookingRequestService;
    }

    public String start(BotUser user) {
        bookingDraftService.getOrCreate(user);
        return "С удовольствием помогу оформить заявку! 💅\n\nКак вас зовут?";
    }

    public String handle(BotUser user, String text) {
        BookingDraft draft = bookingDraftService.findByUser(user);

        if (draft == null) {
            return start(user);
        }

        String answer = text.trim();

        switch (draft.getCurrentStep()) {

            case NAME:
                if (answer.length() < 2 || answer.length() > 100
                        || answer.matches("\\d+")) {
                    return "Пожалуйста, напишите ваше имя (от 2 до 100 символов).";
                }

                draft.setClientName(answer);
                draft.setCurrentStep(BookingDraft.BookingStep.PHONE);
                bookingDraftService.save(draft);

                return "Приятно познакомиться, " + answer
                        + "! 😊\n\nНапишите ваш номер телефона для связи.";

            case PHONE:
                String phone = answer.replaceAll("[^+\\d]", "");
                long digits = phone.chars().filter(Character::isDigit).count();

                if (digits < 7 || digits > 15
                        || (phone.indexOf('+') > 0)
                        || (phone.indexOf('+') == 0 && phone.indexOf('+', 1) >= 0)) {
                    return "Пожалуйста, проверьте номер телефона и отправьте его ещё раз.";
                }

                draft.setPhone(phone);
                draft.setCurrentStep(BookingDraft.BookingStep.SERVICE);
                bookingDraftService.save(draft);

                return "Спасибо! 📞\n\n" + getServicesText();

            case SERVICE:
                String service = parseService(answer);

                if (service == null) {
                    return "Не удалось распознать услугу. Пожалуйста, выберите один из вариантов:\n\n"
                            + getServicesText();
                }

                draft.setService(service);
                draft.setCurrentStep(BookingDraft.BookingStep.DATE);
                bookingDraftService.save(draft);

                return "Отлично! 💅\n\nНа какую дату хотите записаться?\n"
                        + "Напишите дату в формате ДД.ММ.ГГГГ.";

            case DATE:
                LocalDate date;

                try {
                    date = LocalDate.parse(answer, DATE_FORMAT);
                } catch (DateTimeParseException e) {
                    return "Не удалось распознать дату. Напишите её в формате ДД.ММ.ГГГГ.";
                }

                if (date.isBefore(LocalDate.now())) {
                    return "Эта дата уже прошла. Пожалуйста, выберите сегодняшнюю или будущую дату.";
                }

                draft.setDesiredDate(date);
                draft.setCurrentStep(BookingDraft.BookingStep.TIME);
                bookingDraftService.save(draft);

                return "На какое время вам удобно?\n"
                        + "Студия работает ежедневно с 10:00 до 21:00.\n"
                        + "Напишите время в формате ЧЧ:ММ.";

            case TIME:
                LocalTime time;

                try {
                    time = LocalTime.parse(answer);
                } catch (DateTimeParseException e) {
                    return "Не удалось распознать время. Напишите его в формате ЧЧ:ММ.";
                }

                if (time.isBefore(LocalTime.of(10, 0))
                        || time.isAfter(LocalTime.of(21, 0))) {
                    return "Студия работает с 10:00 до 21:00. Выберите время в этом диапазоне.";
                }

                draft.setDesiredTime(time);
                draft.setCurrentStep(BookingDraft.BookingStep.CONFIRMATION);
                bookingDraftService.save(draft);

                return "Проверьте данные заявки:\n\n"
                        + "👤 Имя: " + draft.getClientName() + "\n"
                        + "📞 Телефон: " + draft.getPhone() + "\n"
                        + "💅 Услуга: " + draft.getService() + "\n"
                        + "📅 Дата: " + draft.getDesiredDate().format(DATE_FORMAT) + "\n"
                        + "🕒 Время: " + draft.getDesiredTime() + "\n\n"
                        + "Всё верно? Напишите «Да» для отправки заявки или «Нет» для отмены.";

            case CONFIRMATION:
                if (answer.equalsIgnoreCase("да")) {
                    bookingRequestService.createRequest(
                            user,
                            draft.getClientName(),
                            draft.getPhone(),
                            draft.getService(),
                            draft.getDesiredDate(),
                            draft.getDesiredTime()
                    );

                    bookingDraftService.deleteByUser(user);

                    return "Спасибо! 💅 Ваша заявка передана администратору и ожидает подтверждения.\n"
                            + "Обратите внимание: это ещё не подтверждённая запись.";
                }

                if (answer.equalsIgnoreCase("нет")) {
                    bookingDraftService.deleteByUser(user);
                    return "Хорошо, заявка отменена. Если захотите записаться, я помогу вам снова. 😊";
                }

                return "Пожалуйста, ответьте «Да» или «Нет».";

            default:
                return "Давайте начнём оформление заявки заново. Как вас зовут?";
        }
    }

    private String getServicesText() {
        return """
                💅 Выберите услугу:

                1. Маникюр без покрытия — 1 200 ₽
                2. Маникюр с гель-лаком — 2 200 ₽
                3. Снятие покрытия — 400 ₽
                4. Укрепление ногтей — 500 ₽
                5. Дизайн — от 200 ₽

                Напишите название услуги или её номер.
                """;
    }

    private String parseService(String answer) {
        String normalized = answer.toLowerCase(Locale.ROOT).trim();

        if (normalized.equals("1")) return SERVICES.get(0);
        if (normalized.equals("2")) return SERVICES.get(1);
        if (normalized.equals("3")) return SERVICES.get(2);
        if (normalized.equals("4")) return SERVICES.get(3);
        if (normalized.equals("5")) return SERVICES.get(4);

        for (String service : SERVICES) {
            if (service.toLowerCase(Locale.ROOT).equals(normalized)) {
                return service;
            }
        }

        return null;
    }
}
