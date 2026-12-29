package com.cuper.telegramaibot.handler;

import com.cuper.telegramaibot.booking.SalonCatalog;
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
    public record Reply(BotUser user, String text, BookingDraft.BookingStep step) {}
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

    public DialogRouter(UserService users, BookingDraftService drafts, BookingConversationHandler booking,
                        BookingRequestService requests, ChatMessageService history, CommandHandler commands,
                        ProcessedUpdateRepository seen, EntityManager entities, Clock clock,
                        @Value("${telegram.admin-chat-id}") long admin) {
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
        String reply;
        if (action.equals("/cancel") || action.equals("отменить")) {
            if (draft != null) drafts.deleteByUser(user);
            reply = draft == null ? "Сейчас нет открытой анкеты." : "Заполнение отменено. Черновик удалён.";
        } else if (bookingIntent(action)) {
            reply = booking.start(user);
        } else if (action.equals("услуги и цены") || action.equals("/services")) {
            reply = SalonCatalog.menu();
        } else if (action.equals("мои заявки") || action.equals("/requests")) {
            reply = requests.recent(user);
        } else if (action.equals("/pending") && from.getId() == admin) {
            reply = requests.pending();
        } else if (commands.isCommand(message.getText())) {
            reply = commands.handle(update);
        } else if (text.startsWith("/")) {
            reply = "Неизвестная команда. Список команд — /help.";
        } else if (draft != null) {
            reply = booking.handle(draft, text);
        } else {
            history.save(user, ChatMessage.MessageRole.USER, text);
            return new Reply(user, null, null);
        }
        var next = drafts.findByUser(user);
        return new Reply(user, reply, next == null ? null : next.getCurrentStep());
    }
}
