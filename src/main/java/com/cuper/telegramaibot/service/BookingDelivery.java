package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.WAITING_CONFIRMATION;

@Service
public class BookingDelivery {
    private static final Logger log = LoggerFactory.getLogger(BookingDelivery.class);
    private final BookingRequestRepository requests;
    private final BookingNotificationService notifications;
    private final TransactionTemplate tx;
    private final Clock clock;

    public BookingDelivery(BookingRequestRepository requests, BookingNotificationService notifications,
                           PlatformTransactionManager transactions, Clock clock) {
        this.requests = requests;
        this.notifications = notifications;
        this.clock = clock;
        tx = new TransactionTemplate(transactions);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener
    public void afterCommit(BookingRequestService.NotificationDue event) {
        deliver(event.id());
    }

    @Scheduled(fixedDelayString = "${booking.retry-ms:15000}")
    public void retryPending() {
        requests.findTop20ByNotifyAtLessThanEqualOrderByNotifyAt(clock.instant())
                .forEach(r -> deliver(r.getId()));
    }

    private void deliver(Long id) {
        // Short lease: after a crash the job becomes available again. No lock during Telegram I/O.
        var job = tx.execute(s -> requests.findLockedById(id)
                .filter(r -> r.claim(clock.instant())).orElse(null));
        if (job == null) return;
        boolean sent = job.getStatus() == WAITING_CONFIRMATION || job.isWithdrawn()
                ? notifications.notifyAdmin(job) : notifications.notifyClient(job);
        if (!sent) log.warn("Telegram delivery pending for request {}, attempt {}", id, job.getAttempts());
        tx.executeWithoutResult(s -> requests.findLockedById(id)
                .filter(r -> r.getStatus() == job.getStatus() && r.getAttempts() == job.getAttempts())
                .ifPresent(r -> r.finishAttempt(clock.instant(), sent)));
    }
}
