package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.keyboard.MainKeyboard;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

import static com.cuper.telegramaibot.entity.BookingDraft.BookingStep.*;
import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.*;

@Service
public class RebookingService {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"));
    private static final Pattern CHOICE = Pattern.compile("retry:([1-9][0-9]{0,18}):(day|more|(?:[01][0-9]|2[0-3]):[0-5][0-9])");
    private static final int QUICK_CHOICES = 8;
    private final AppointmentSchedule schedule;
    private final BookingRequestRepository requests;
    private final BookingDraftService drafts;
    private final BookingConversationHandler conversation;
    private final MainKeyboard keyboard;
    private final StudioCatalog catalog;
    private final Clock clock;

    public RebookingService(AppointmentSchedule schedule, BookingRequestRepository requests, BookingDraftService drafts,
                            BookingConversationHandler conversation, MainKeyboard keyboard, StudioCatalog catalog, Clock clock) {
        this.schedule = schedule;
        this.requests = requests;
        this.drafts = drafts;
        this.conversation = conversation;
        this.keyboard = keyboard;
        this.catalog = catalog;
        this.clock = clock;
    }

    private void copy(BookingRequest source, BookingDraft draft) {
        draft.setUser(source.getUser());
        draft.setClientName(source.getClientName());
        draft.setPhone(source.getPhone());
        draft.setService(source.getService());
        draft.setSpecialist(source.getSpecialist());
        draft.setDesiredDate(source.getDesiredDate());
        // A rejected move must still replace the original visit, not create a second one.
        draft.setOriginalId(source.getOriginalId());
    }

    private boolean current(BookingRequest source) {
        if (requests.existsByUserAndServiceAndIdGreaterThan(source.getUser(), source.getService(), source.getId())) {
            return false;
        }
        if (source.getOriginalId() == null) return true;
        return requests.findById(source.getOriginalId())
                .filter(r -> BookingRequestService.belongsTo(r, source.getUser()))
                .filter(r -> r.getStatus() == CONFIRMED && r.start().isAfter(LocalDateTime.now(clock)))
                .isPresent() && requests.findByOriginalIdAndStatus(source.getOriginalId(), WAITING_CONFIRMATION).isEmpty();
    }

    private InlineKeyboardButton option(BookingRequest source, String caption, String value) {
        return InlineKeyboardButton.builder().text(caption).callbackData("retry:" + source.getId() + ":" + value).build();
    }

    // Delivery may run after commit or in the retry worker. Build fresh choices without changing any open draft.
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public SendMessage offer(BookingRequest source) {
        var message = SendMessage.builder().chatId(source.getUser().getTelegramId().toString());
        var date = source.getDesiredDate().format(DAY);
        var time = source.getDesiredTime();
        var text = "Заявка №" + source.getId() + " отклонена.\n" + source.getService()
                + " · " + source.specialistLabel() + "\n" + date + " в " + time + " не получится.";
        if (!current(source)) return message.text(text + "\nПроверьте статус визита в «Моих заявках».").build();
        if (source.getOriginalId() != null) text += "\nПрежняя запись №" + source.getOriginalId() + " сохранена.";
        if (catalog.qualified(source.getService()).isEmpty()) {
            return message.text(text + "\nУслуга сейчас недоступна. Посмотрите другие услуги через /services.").build();
        }
        var preview = new BookingDraft();
        copy(source, preview);
        var slots = schedule.suggestions(preview).stream()
                .sorted(Comparator.comparing((LocalTime t) -> !t.isAfter(time))
                        .thenComparing(t -> Duration.between(time, t).abs()))
                .toList();
        List<InlineKeyboardRow> rows = new ArrayList<>();
        if (!slots.isEmpty()) {
            text += "\n\nНа " + date + " есть другое время. Какое вам подходит?";
            for (int i = 0; i < Math.min(slots.size(), QUICK_CHOICES); i++) {
                if (i % 4 == 0) rows.add(new InlineKeyboardRow());
                String label = slots.get(i).toString();
                rows.getLast().add(option(source, label, label));
            }
            if (slots.size() > QUICK_CHOICES) {
                rows.add(new InlineKeyboardRow(option(source, "Всё время на " + date, "more")));
            }
        } else {
            text += "\n\nНа эту дату других вариантов нет. Выберите другой день.";
        }
        rows.add(new InlineKeyboardRow(option(source, "Выбрать другой день", "day")));
        return message.text(text).replyMarkup(InlineKeyboardMarkup.builder().keyboard(rows).build()).build();
    }

    public record Result(String text, ReplyKeyboardMarkup keyboard) {
        static Result alert(String message) { return new Result(message, null); }
    }

    @Transactional
    public Result choose(long actor, String data) {
        var invalid = Result.alert("Предложение недоступно. Откройте «Мои заявки».");
        var match = CHOICE.matcher(data);
        if (!match.matches()) return invalid;
        long id;
        try {
            id = Long.parseLong(match.group(1));
        } catch (NumberFormatException e) {
            return invalid;
        }
        var source = requests.findLockedById(id).orElse(null);
        if (source == null || !source.isDeclined() || source.getUser().getTelegramId() != actor) return invalid;
        var user = source.getUser();
        if (drafts.findByUser(user) != null) {
            return Result.alert("У вас уже есть анкета. Продолжите её через /book или закройте командой /cancel.");
        }
        if (!current(source)) {
            return invalid;
        }
        var people = catalog.qualified(source.getService());
        if (people.isEmpty()) return Result.alert("Услуга больше недоступна. Откройте /services.");
        var draft = drafts.getOrCreate(user);
        copy(source, draft);
        draft.setCalendarStart(LocalDate.now(clock));
        var choice = match.group(2);
        String note = "";
        if (draft.getSpecialist() != null && !people.contains(draft.getSpecialist())) {
            draft.setSpecialist(null);
            choice = "day";
            note = "Мастер больше не принимает на эту услугу. Выберите другого мастера.\n\n";
        }
        if ("day".equals(choice)) {
            draft.setCurrentStep(DATE);
        } else {
            var slots = schedule.suggestions(draft);
            if (slots.isEmpty()) {
                draft.setCurrentStep(DATE);
                note = "На выбранную дату время закончилось. Выберите другой день.\n\n";
            } else if ("more".equals(choice)) {
                draft.setCurrentStep(TIME);
            } else {
                LocalTime selected = LocalTime.parse(choice);
                if (slots.contains(selected)) {
                    draft.setDesiredTime(selected);
                    draft.setCurrentStep(CONFIRMATION);
                } else {
                    draft.setCurrentStep(TIME);
                    note = "Это время уже недоступно. Выберите другое на тот же день.\n\n";
                }
            }
        }
        drafts.save(draft);
        return new Result(note + conversation.start(user), keyboard.create(draft));
    }
}
