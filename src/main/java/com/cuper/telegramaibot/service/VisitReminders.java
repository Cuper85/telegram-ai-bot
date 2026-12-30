package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.CONFIRMED;

@Service
public class VisitReminders {
    private final StudioCatalog catalog;
    private final BookingRequestRepository requests;
    private final TelegramMessageSender telegram;
    private final Clock clock;
    private final TransactionTemplate tx;

    public VisitReminders(BookingRequestRepository requests, TelegramMessageSender telegram,
                          Clock clock, PlatformTransactionManager manager, StudioCatalog catalog) {
        this.catalog = catalog;
        this.requests = requests;
        this.telegram = telegram;
        this.clock = clock;
        this.tx = new TransactionTemplate(manager);
    }

    @Scheduled(fixedDelayString = "${booking.reminder-poll-ms:60000}")
    public void sendDue() {
        requests.findTop20ByRemindAtLessThanEqualAndNotifyAtIsNullOrderByRemindAt(clock.instant())
                .forEach(r -> send(r.getId()));
    }

    private void send(Long id) {
        var now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        var lease = now.plusSeconds(900);
        BookingRequest visit = tx.execute(s -> {
            var row = requests.findLockedById(id).orElse(null);
            if (row == null || row.getRemindAt() == null || row.getRemindAt().isAfter(clock.instant())
                    || row.getNotifyAt() != null) return null;
            if (row.getUser().getTelegramId() == null || row.getStatus() != CONFIRMED || !row.start().isAfter(LocalDateTime.now(clock))) {
                row.setRemindAt(null);
                return null;
            }
            row.setRemindAt(lease);
            return row;
        });
        if (visit == null) return;
        String text = "Напоминаем о визите №" + id + " в " + catalog.settings().getTitle() + ".\n"
                + visit.start().format(BookingRequestService.DATE_TIME) + " · " + visit.specialistLabel()
                + "\n" + visit.getService() + "\nПеренести или отменить визит можно в разделе «Мои заявки».";
        if (telegram.send(visit.getUser().getTelegramId(), text)) {
            tx.executeWithoutResult(s -> requests.findLockedById(id)
                    .filter(row -> Objects.equals(row.getRemindAt(), lease))
                    .ifPresent(BookingRequest::finishReminder));
        }
    }
}
