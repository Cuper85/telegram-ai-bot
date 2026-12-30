package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;

import java.time.*;
import java.util.*;
import static com.cuper.telegramaibot.entity.WaitEntry.State.*;

@Service
public class WaitlistService {
    private final WaitEntryRepository queue;
    private final BookingRequestRepository visits;
    private final StudioCatalog catalog;
    private final BookingRequestService bookings;
    private final AppointmentSchedule schedule;
    private final Clock clock;
    private final TelegramMessageSender telegram;
    private final TransactionTemplate tx;

    public WaitlistService(WaitEntryRepository queue, BookingRequestRepository visits, StudioCatalog catalog,
                           BookingRequestService bookings, AppointmentSchedule schedule, Clock clock,
                           TelegramMessageSender telegram, PlatformTransactionManager manager) {
        this.queue = queue;
        this.visits = visits;
        this.catalog = catalog;
        this.bookings = bookings;
        this.schedule = schedule;
        this.clock = clock;
        this.telegram = telegram;
        tx = new TransactionTemplate(manager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    private BookingDraft draft(WaitEntry w) {
        var draft = new BookingDraft();
        draft.setUser(w.user);
        draft.setClientName(w.name);
        draft.setPhone(w.phone);
        draft.setService(w.service);
        draft.setSpecialist(w.offeredStaff);
        draft.setDesiredDate(w.offered.toLocalDate());
        draft.setDesiredTime(w.offered.toLocalTime());
        return draft;
    }

    private boolean available(WaitEntry w) {
        if (w.state != OFFERED || !w.offered.isAfter(LocalDateTime.now(clock))) return false;
        var item = catalog.items().stream().filter(o -> o.getName().equals(w.service)).findFirst();
        if (item.isEmpty() || item.get().getPrice() != w.price || item.get().getMinutes() != w.minutes
                || item.get().isStartingAt() != w.startingAt) return false;
        var start = w.offered;
        boolean clientBusy = visits.findByDesiredDateAndStatus(start.toLocalDate(), BookingRequest.BookingStatus.CONFIRMED)
                .stream().anyMatch(r -> r.getUser().getId().equals(w.user.getId())
                        && r.start().isBefore(start.plusMinutes(w.minutes)) && r.start().plusMinutes(r.duration()).isAfter(start));
        return !clientBusy && schedule.canRequest(draft(w), start.toLocalTime());
    }

    // Persist offers in the transaction releasing the visit. Telegram I/O happens only after commit.
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void released(BookingRequestService.Released event) {
        catalog.lockRevision();
        refreshOffers();
        var old = visits.findById(event.visitId()).orElseThrow();
        var day = old.getDesiredDate();
        var entries = queue.findByStateOrderById(WAITING);
        if (entries.isEmpty()) return;
        var items = catalog.bookable();
        var offered = new HashSet<Long>();
        for (var w : entries) {
            long user = w.user.getId();
            if (user == old.getUser().getId() || offered.contains(user) || day.isBefore(w.first) || day.isAfter(w.last)
                    || (w.staff != null && !w.staff.equals(old.getSpecialist()))) continue;
            var item = items.stream().filter(o -> o.getName().equals(w.service)
                    && o.getStaff().contains(old.getSpecialist())).findFirst().orElse(null);
            if (item == null) continue;
            LocalDateTime start = old.start().isBefore(day.atTime(w.start)) ? day.atTime(w.start) : old.start();
            LocalDateTime limit = old.start().plusMinutes(old.duration());
            if (limit.isAfter(day.atTime(w.end))) limit = day.atTime(w.end);
            if (start.plusMinutes(item.getMinutes()).isAfter(limit)) continue;
            w.state = OFFERED;
            w.offeredStaff = old.getSpecialist();
            w.offered = start;
            w.price = item.getPrice();
            w.startingAt = item.isStartingAt();
            w.minutes = item.getMinutes();
            if (!available(w)) {
                // A partial move can leave just the end of the previous interval free.
                final var end = limit;
                var choice = schedule.suggestions(draft(w)).stream().map(day::atTime)
                        .filter(t -> !t.isBefore(start) && !t.plusMinutes(w.minutes).isAfter(end)).findFirst();
                if (choice.isEmpty()) { w.clear(WAITING); continue; }
                w.offered = choice.get();
                if (!available(w)) { w.clear(WAITING); continue; }
            }
            offered.add(user);
            w.sourceId = old.getId();
            if (w.user.getTelegramId() != null) w.sendAt = clock.instant();
        }
    }

    @TransactionalEventListener
    public void dispatch(BookingRequestService.Released event) { sendPending(); }

    @Scheduled(fixedDelayString = "${booking.waitlist-poll-ms:30000}")
    public void poll() {
        if (queue.existsByState(OFFERED)) {
            tx.executeWithoutResult(status -> {
                catalog.lockRevision();
                refreshOffers();
            });
        }
        sendPending();
    }

    // Even a delivered offer can become stale through a regular booking or a change of shift.
    private void refreshOffers() {
        for (var offer : queue.findByStateOrderById(OFFERED)) {
            if (!available(offer)) offer.clear(offer.last.isBefore(LocalDate.now(clock)) ? CLOSED : WAITING);
        }
    }

    private void sendPending() {
        for (var w : queue.findTop20BySendAtLessThanEqualOrderBySendAt(clock.instant())) {
            var job = tx.execute(status -> {
                var current = queue.findLockedById(w.id).orElse(null);
                if (current == null || current.sendAt == null || current.sendAt.isAfter(clock.instant())) return null;
                if (!available(current)) { current.clear(WAITING); return null; }
                current.sendAt = clock.instant().plusSeconds(120);
                return current;
            });
            if (job == null) continue;
            String key = "wait:" + job.id + ":" + job.sourceId + ":";
            var row = new InlineKeyboardRow(
                    InlineKeyboardButton.builder().text("Записаться").callbackData(key + "take").build(),
                    InlineKeyboardButton.builder().text("Пропустить").callbackData(key + "skip").build(),
                    InlineKeyboardButton.builder().text("Выйти").callbackData(key + "stop").build());
            var message = SendMessage.builder().chatId(job.user.getTelegramId().toString())
                    .text("Освободилось время из листа ожидания!\n" + job.offered.format(BookingRequestService.DATE_TIME)
                            + " · " + job.offeredStaff + "\n" + job.service + " · " + job.minutes + " мин · "
                            + (job.startingAt ? "от " : "") + job.price + " ₽\nКнопка «Записаться» подтвердит визит, если место ещё свободно.")
                    .replyMarkup(InlineKeyboardMarkup.builder().keyboard(List.of(row)).build()).build();
            if (telegram.send(message)) {
                tx.executeWithoutResult(s -> queue.findLockedById(job.id)
                        .filter(v -> Objects.equals(v.sourceId, job.sourceId)).ifPresent(v -> v.sendAt = null));
            }
        }
    }

    @Transactional
    public String decide(Long actor, long id, Long source, String action) {
        long revision = catalog.lockRevision();
        var w = queue.findLockedById(id).orElseThrow(() -> new IllegalArgumentException("Предложение не найдено."));
        if (actor != null && !actor.equals(w.user.getTelegramId())) throw new IllegalArgumentException("Предложение недоступно.");
        if ("stop".equals(action) && (actor == null || Objects.equals(w.sourceId, source))) {
            w.clear(CLOSED);
            return "Запрос удалён из листа ожидания.";
        }
        if (w.state != OFFERED || !Objects.equals(w.sourceId, source)) return "Предложение уже неактуально.";
        if ("skip".equals(action)) {
            w.clear(WAITING);
            return "Ожидаем другое время.";
        }
        if (!"take".equals(action)) throw new IllegalArgumentException("Неизвестное действие.");
        if (!available(w)) {
            w.clear(WAITING);
            return "Время или условия изменились. Вы остались в листе ожидания.";
        }
        w.visitId = bookings.scheduleFromPanel(draft(w), revision);
        w.clear(BOOKED);
        refreshOffers();
        return "Визит №" + w.visitId + " подтверждён.";
    }
}
