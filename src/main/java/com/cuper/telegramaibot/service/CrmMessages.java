package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.*;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.*;

import java.time.*;
import java.util.*;
import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.*;
import static com.cuper.telegramaibot.entity.CrmDelivery.Kind.*;

@Service
public class CrmMessages {
    private final CrmDeliveryRepository deliveries;
    private final UserRepository users;
    private final BookingRequestRepository visits;
    private final StudioCatalog catalog;
    private final TelegramMessageSender telegram;
    private final Clock clock;
    private final TransactionTemplate tx;

    public CrmMessages(CrmDeliveryRepository deliveries, UserRepository users, BookingRequestRepository visits,
                       StudioCatalog catalog, TelegramMessageSender telegram, Clock clock, PlatformTransactionManager manager) {
        this.deliveries = deliveries;
        this.users = users;
        this.visits = visits;
        this.catalog = catalog;
        this.telegram = telegram;
        this.clock = clock;
        this.tx = new TransactionTemplate(manager);
    }

    record Job(String key, SendMessage message) {}

    @Scheduled(fixedDelayString = "${booking.crm-poll-ms:900000}")
    public void poll() {
        int hour = LocalTime.now(clock).getHour();
        if (hour < 10 || hour >= 20) return;
        var config = catalog.settings();
        if (!config.birthdays() && !config.reviews() && !config.invites()) return;
        for (var client : users.findByCrmConsentTrueAndTelegramIdNotNull()) {
            // One message per customer per tick. Never hold a DB lock while talking to Telegram.
            Job job = tx.execute(status -> claim(client.getId()));
            if (job != null && telegram.send(job.message())) {
                tx.executeWithoutResult(status -> deliveries.findById(job.key()).ifPresent(d -> {
                    d.sentAt = clock.instant();
                    d.retryAt = null;
                }));
            }
        }
    }

    private Job claim(long id) {
        var client = users.findLockedById(id).orElse(null);
        if (client == null || client.getTelegramId() == null || !client.hasConsent()) return null;
        var cfg = catalog.settings();
        var now = LocalDateTime.now(clock);
        var today = now.toLocalDate();
        if (cfg.birthdays() && client.birthday() != null
                && MonthDay.parse("--" + client.birthday()).atYear(today.getYear()).equals(today)) {
            var job = reserve(client, BIRTHDAY, null, today.getYear(),
                    "С днём рождения! 🌙 Команда «" + cfg.getTitle() + "» желает вам радости и времени для себя.");
            if (job != null) return job;
        }
        var rows = visits.findByUserOrderByIdDesc(client, Pageable.unpaged());
        var attended = rows.stream().filter(v -> v.getStatus() == CONFIRMED && Boolean.TRUE.equals(v.getAttended()))
                .sorted(Comparator.comparing(BookingRequest::start).reversed()).toList();
        if (attended.isEmpty()) return null;
        if (cfg.reviews()) {
            for (var visit : attended) {
                var end = visit.start().plusMinutes(visit.duration());
                if (visit.getRating() != null || end.isBefore(now.minusDays(2)) || end.isAfter(now)) continue;
                var job = reserve(client, REVIEW, visit.getId(), visit.getId(),
                        "Как прошёл визит в «" + cfg.getTitle() + "»?\n" + visit.getService() + " · "
                        + visit.start().format(BookingRequestService.DATE_TIME)
                        + "\nОцените от 1 до 5. Чтобы дополнить оценку, отправьте, например,\n/review "
                        + visit.getId() + " 5 Всё понравилось");
                if (job != null) return job;
            }
        }
        var last = attended.getFirst();
        if (cfg.invites() && !last.getDesiredDate().plusDays(cfg.returnDays()).isAfter(today)
                && rows.stream().noneMatch(v -> (v.getStatus() == CONFIRMED || v.getStatus() == WAITING_CONFIRMATION)
                && v.start().plusMinutes(v.duration()).isAfter(now))) {
            return reserve(client, RETURN, last.getId(), last.getId(), "Будем рады снова видеть вас в «"
                    + cfg.getTitle() + "»! Выбрать удобную дату и мастера можно через /book.");
        }
        return null;
    }

    private Job reserve(BotUser client, CrmDelivery.Kind kind, Long visit, long occurrence, String text) {
        String key = client.getId() + ":" + kind + ":" + occurrence;
        var d = deliveries.findById(key).orElseGet(CrmDelivery::new);
        if (d.sentAt != null || d.attempts >= 3 || (d.retryAt != null && d.retryAt.isAfter(clock.instant()))) return null;
        d.eventKey = key;
        d.kind = kind;
        d.clientId = client.getId();
        d.visitId = visit;
        d.attempts++;
        d.retryAt = clock.instant().plusSeconds(1800);
        deliveries.save(d);
        var message = SendMessage.builder().chatId(client.getTelegramId().toString())
                .text(text + "\n\nОтключить поздравления, приглашения и запросы отзывов — /stopcrm");
        if (kind == REVIEW) {
            var row = new InlineKeyboardRow();
            for (int score = 1; score <= 5; score++) {
                row.add(InlineKeyboardButton.builder().text(score + " ★").callbackData("rate:" + visit + ":" + score).build());
            }
            message.replyMarkup(InlineKeyboardMarkup.builder().keyboard(List.of(row)).build());
        }
        return new Job(key, message.build());
    }
}
