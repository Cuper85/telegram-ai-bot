package com.cuper.telegramaibot.handler;

import com.cuper.telegramaibot.service.StudioCatalog;
import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.keyboard.MainKeyboard;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.ProcessedUpdateRepository;
import com.cuper.telegramaibot.service.*;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

@Service
public class DialogRouter {
    private final StudioCatalog catalog;
    private final CrmService crm;
    public record Reply(BotUser user, String text, ReplyKeyboardMarkup keyboard) {}
    private static final Set<String> INTENTS = Set.of("записаться", "хочу записаться", "запишите меня",
            "давайте запишемся", "оформить запись", "хочу оформить запись", "можно записаться", "/book");

    private static boolean bookingIntent(String text) {
        String request = text.replaceFirst("^(?:здравствуйте|добрый день|привет)[,!. ]+", "")
                .replaceFirst("^я +", "");
        return INTENTS.contains(request) || INTENTS.stream()
                .anyMatch(phrase -> request.startsWith(phrase + " на "));
    }

    private final UserService users;
    private final BookingDraftService drafts;
    private final BookingConversationHandler booking;
    private final BookingRequestService requests;
    private final ChatMessageService history;
    private final CommandHandler commands;
    private final ProcessedUpdateRepository seen;
    private final EntityManager entities;
    private final Clock clock;
    private final long admin;
    private final MainKeyboard keyboard;
    private final VisitManager visits;

    public DialogRouter(UserService users, BookingDraftService drafts, BookingConversationHandler booking,
                        BookingRequestService requests, ChatMessageService history, CommandHandler commands,
                        ProcessedUpdateRepository seen, EntityManager entities, Clock clock,
                        MainKeyboard keyboard, VisitManager visits,
                        @Value("${telegram.admin-chat-id}") long admin, StudioCatalog catalog, CrmService crm) {
        this.crm = crm;
        this.catalog = catalog;
        if (admin <= 0) throw new IllegalArgumentException("Use a private administrator chat");
        this.users = users;
        this.drafts = drafts;
        this.booking = booking;
        this.requests = requests;
        this.history = history;
        this.commands = commands;
        this.seen = seen;
        this.entities = entities;
        this.clock = clock;
        this.admin = admin;
        this.keyboard = keyboard;
        this.visits = visits;
    }

    @Scheduled(fixedDelay = 3600000)
    public void cleanup() {
        seen.purgeBefore(clock.instant().minus(Duration.ofDays(3)));
    }

    @Transactional
    public Reply route(Update update) {
        var message = update.getMessage();
        var from = message.getFrom();
        String key = from.getId() + ":" + update.getUpdateId();
        if (seen.existsById(key)) return null;
        // Claim the update in the same transaction as changing the draft and enqueuing the decision.
        entities.persist(new ProcessedUpdate(key, clock.instant()));
        entities.flush();
        var user = users.registerOrUpdateUser(from.getId(), from.getUserName(),
                from.getFirstName(), from.getLastName(), from.getLanguageCode());
        String text = message.getText().strip();
        String action = text.toLowerCase(Locale.ROOT).replaceFirst("[.!?]+$", "").strip();
        BookingDraft draft = drafts.findByUser(user);
        Reply management = visits.handle(user, action, draft);
        if (management != null) return management;
        String reply;
        if (action.equals("/stopcrm")) {
            user.preferences(user.birthday(), false, clock.instant());
            reply = "Приглашения, поздравления и запросы отзывов отключены. Уведомления о записи остаются.";
        } else if (action.equals("/bonus")) {
            reply = "Баланс бонусов: " + crm.balance(user, null) + ". Один бонус равен одному рублю."
                    + " Можно списать до " + catalog.settings().spendPercent() + "% суммы после скидки.";
        } else if (action.equals("/review") || action.startsWith("/review ")) {
            var parts = text.split("\\s+", 4);
            try {
                if (parts.length < 3) throw new NumberFormatException();
                crm.rate(from.getId(), Long.parseLong(parts[1]), Integer.parseInt(parts[2]), parts.length == 4 ? parts[3] : null);
                reply = "Спасибо за отзыв!";
            } catch (NumberFormatException ex) {
                reply = "Формат: /review номер_визита оценка текст. Пример: /review 12 5 Всё понравилось";
            } catch (IllegalArgumentException ex) {
                reply = ex.getMessage();
            }
        } else if (action.equals("/cancel") || action.equals("отменить")) {
            if (draft != null) drafts.deleteByUser(user);
            reply = draft == null ? "Сейчас нет открытой анкеты." : "Заполнение отменено. Черновик удалён.";
        } else if (bookingIntent(action)) {
            reply = booking.start(user);
        } else if (action.equals("услуги и цены") || action.equals("/services")) {
            reply = catalog.menu();
        } else if (action.equals("/pending") && from.getId() == admin) {
            reply = requests.pending();
        } else if (from.getId() == admin && (action.equals("/today") || action.equals("/tomorrow")
                || action.equals("/schedule") || action.startsWith("/schedule "))) {
            reply = requests.agenda(action);
        } else if (commands.isCommand(message.getText())) {
            reply = commands.handle(update);
            if (action.equals("/help")) reply += "\n/bonus — баланс бонусов\n/review — оставить отзыв\n/stopcrm — отключить сообщения студии";
            if (from.getId() == admin && (action.equals("/help") || action.equals("/start"))) {
                reply += "\n\nАдминистратор\n/pending — заявки\n/today — сегодня\n/tomorrow — завтра"
                        + "\n/schedule ДД.ММ.ГГГГ — расписание на дату";
            }
        } else if (text.startsWith("/")) {
            reply = "Неизвестная команда. Список команд — /help.";
        } else if (draft != null) {
            reply = booking.handle(draft, text);
        } else {
            history.save(user, ChatMessage.MessageRole.USER, text);
            return new Reply(user, null, keyboard.create(null));
        }
        var next = drafts.findByUser(user);
        return new Reply(user, reply, keyboard.create(next));
    }
}
