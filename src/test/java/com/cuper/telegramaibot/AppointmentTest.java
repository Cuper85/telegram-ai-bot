package com.cuper.telegramaibot;

import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.keyboard.MainKeyboard;
import com.cuper.telegramaibot.repository.*;
import com.cuper.telegramaibot.service.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.*;

class AppointmentTest extends SalonScenario {
    @Autowired VisitReminders reminders;
    @Autowired BookingRequestService decisions;
    @Autowired AppointmentSchedule calendar;

    private LocalDate future() { return LocalDate.now(ZoneId.of("Europe/Moscow")).plusDays(5); }
    private String day(int offset) { return future().plusDays(offset).format(DateTimeFormatter.ofPattern("dd.MM.uuuu")); }
    private BookingRequest get(long id) { return requests.findById(id).orElseThrow(); }
    private List<String> keys() {
        var board = (ReplyKeyboardMarkup) sent.getLast().getReplyMarkup();
        return board.getKeyboard().stream().flatMap(Collection::stream).map(b -> b.getText()).toList();
    }

    private long submit(String specialist, String time) {
        say("/book", "Тест", PHONE, "2", specialist, day(0), time, "Да");
        return mine().stream().mapToLong(BookingRequest::getId).max().orElseThrow();
    }

    private long confirmed() {
        long id = submit("Анна", "15:00");
        click(991, "confirm", id);
        assertEquals(CONFIRMED, get(id).getStatus());
        return id;
    }

    private long move(long id) {
        say("Мои заявки");
        assertTrue(keys().contains("Перенести №" + id));
        say("Перенести №" + id, day(1), "11:30", "Да");
        assertEquals(CONFIRMED, get(id).getStatus());
        return mine().stream().filter(r -> Objects.equals(r.getOriginalId(), id))
                .mapToLong(BookingRequest::getId).max().orElseThrow();
    }

    @Test void calendarPaginatesAndShowsOnlyQualifiedStaff() {
        say("Записаться", "Алина", PHONE, "2");
        assertTrue(keys().containsAll(List.of("Анна", "Екатерина", "Любой мастер")));
        assertFalse(keys().contains("Мария"));
        var first = draft().getCalendarStart();
        say("Анна", "Неделя →");
        assertEquals(first.plusDays(7), draft().getCalendarStart());
        var button = MainKeyboard.dayLabel(first.plusDays(9));
        assertTrue(keys().contains(button));
        say(button);
        assertEquals(first.plusDays(9), draft().getDesiredDate());
        assertTrue(keys().contains("19:00"));
        assertFalse(keys().contains("19:30"));
        say("19:01");
        assertEquals(BookingDraft.BookingStep.TIME, draft().getCurrentStep());
        say("19:00", "Да");
        assertEquals("Анна", mine().getFirst().getSpecialist());
        assertEquals(120, mine().getFirst().duration());
        verifyNoInteractions(ai);
    }

    @Test void changingServiceClearsSpecialist() {
        say("/book", "Алина", PHONE, "2", "Анна", "Назад", "5");
        assertEquals("Мария", draft().getSpecialist());
        say("Анна");
        assertEquals("Мария", draft().getSpecialist());
        say(day(0), "20:30", "Да");
        assertEquals(30, mine().getFirst().duration());
    }

    @Test void overlapsAreExcludedButAdjacentVisitsAreAllowed() {
        confirmed();
        say("/book", "Клиент", PHONE, "2", "Анна", day(0));
        assertTrue(keys().containsAll(List.of("13:00", "17:00")));
        assertFalse(keys().contains("13:30"));
        assertFalse(keys().contains("16:30"));
        say("14:20");
        assertEquals(BookingDraft.BookingStep.TIME, draft().getCurrentStep());
        say("Назад", "Екатерина", day(0));
        assertTrue(keys().contains("15:00"));
    }

    @Test void twoConcurrentDecisionsCannotBookOneSpecialistTwice() throws Exception {
        var a = submit("Анна", "12:00");
        var b = submit("Анна", "13:30");
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var start = new java.util.concurrent.CyclicBarrier(2);
            var one = executor.submit(() -> { start.await(); return decisions.confirmRequest(a); });
            var two = executor.submit(() -> { start.await(); return decisions.confirmRequest(b); });
            var replies = List.of(one.get(), two.get());
            assertEquals(1, replies.stream().filter(t -> t.contains("сохранено")).count());
        }
        assertEquals(1, mine().stream().filter(r -> r.getStatus() == CONFIRMED).count());
        assertEquals(1, mine().stream().filter(r -> r.getStatus() == WAITING_CONFIRMATION).count());
    }

    @Test void anySpecialistGetsRemainingQualifiedPerson() {
        var first = submit("Анна", "12:00");
        var second = submit("Любой мастер", "12:00");
        click(991, "confirm", first);
        click(991, "confirm", second);
        assertEquals("Анна", get(first).getSpecialist());
        assertEquals("Екатерина", get(second).getSpecialist());
        assertEquals(CONFIRMED, get(second).getStatus());
    }

    @Test void rejectedMovePreservesExistingVisitAndReminder() {
        var id = confirmed();
        var due = get(id).getRemindAt();
        var replacement = move(id);
        say("Перенести №" + id);
        assertTrue(drafts.findByUser(user()).isEmpty());
        click(991, "cancel", replacement);
        assertEquals(CANCELLED, get(replacement).getStatus());
        assertEquals(CONFIRMED, get(id).getStatus());
        assertEquals(due, get(id).getRemindAt());
        assertTrue(sent.getLast().getText().contains("Прежняя запись"));
    }

    @Test void acceptedMoveReleasesOldTimeAndTransfersReminder() {
        var id = confirmed();
        var next = move(id);
        click(991, "confirm", next);
        assertEquals(next, get(id).getReplacedBy());
        assertEquals(CANCELLED, get(id).getStatus());
        assertNull(get(id).getRemindAt());
        assertEquals(CONFIRMED, get(next).getStatus());
        assertNotNull(get(next).getRemindAt());
        assertEquals(future().plusDays(1), get(next).getDesiredDate());
        say("/book", "Тест", PHONE, "2", "Анна", day(0));
        assertTrue(calendar.suggestions(draft()).contains(LocalTime.of(15, 0)));
    }

    @Test void cancellingAnOpenMoveLeavesOriginalActive() {
        var id = confirmed();
        var next = move(id);
        say("Отменить №" + next);
        assertTrue(keys().contains("Да, отменить №" + next));
        assertEquals(WAITING_CONFIRMATION, get(next).getStatus());
        say("Да, отменить №" + next);
        assertEquals(CONFIRMED, get(id).getStatus());
        assertTrue(get(next).isWithdrawn());
        assertTrue(sent.stream().anyMatch(m -> "991".equals(m.getChatId())
                && m.getText().contains("Клиент отменил заявку №" + next)));
    }

    @Test void cancellingOriginalClosesPendingReplacementAndBlocksStaleApproval() {
        var id = confirmed();
        var next = move(id);
        say("Отменить №" + id, "Да, отменить №" + id);
        click(991, "confirm", next);
        assertTrue(get(id).isWithdrawn());
        assertTrue(get(next).isWithdrawn());
        assertNull(get(id).getRemindAt());
        assertEquals(CANCELLED, get(next).getStatus());
        say("Да, отменить №" + id);
        assertTrue(sent.getLast().getText().contains("недоступна"));
    }

    @Test void otherClientsCannotChangeOrReadAVisit() {
        var id = confirmed();
        long other = SEQUENCE.incrementAndGet();
        for (String cmd : List.of("Мои заявки", "Перенести №", "Отменить №", "Да, отменить №")) {
            var update = input(cmd.endsWith("№") ? cmd + id : cmd, other);
            update.getMessage().setFrom(new User(other, "Другой", false));
            update.getMessage().setChat(new Chat(other, "private"));
            bot.consume(update);
            assertFalse(sent.getLast().getText().contains("Анна"));
            assertFalse(sent.getLast().getText().contains(PHONE));
        }
        assertEquals(CONFIRMED, get(id).getStatus());
        assertTrue(drafts.findByUser(users.findByTelegramId(other).orElseThrow()).isEmpty());
    }

    @Test void reminderIsSentOnceOnlyWhenDue() {
        var id = confirmed();
        var visit = get(id);
        assertEquals(visit.start().atZone(ZoneId.of("Europe/Moscow")).toInstant().minus(Duration.ofDays(1)),
                visit.getRemindAt());
        sent.clear();
        reminders.sendDue();
        assertTrue(sent.isEmpty());
        visit.setRemindAt(Instant.EPOCH);
        requests.save(visit);
        reminders.sendDue();
        reminders.sendDue();
        assertEquals(1, sent.size());
        assertTrue(sent.getFirst().getText().contains("Напоминаем о визите"));
        assertEquals(Long.toString(uid), sent.getFirst().getChatId());
        assertNull(get(id).getRemindAt());
    }

    @Test void failedReminderIsRetriedAndCancelledVisitDoesNotRemind() throws Exception {
        var id = confirmed();
        var visit = get(id);
        visit.setRemindAt(Instant.EPOCH);
        requests.save(visit);
        sent.clear();
        doThrow(new TelegramApiException("offline")).doReturn(new Message())
                .when(telegram).execute(any(SendMessage.class));
        reminders.sendDue();
        assertTrue(get(id).getRemindAt().isAfter(Instant.now()));
        say("Да, отменить №" + id);
        assertNull(get(id).getRemindAt());
        reminders.sendDue();
        var all = org.mockito.ArgumentCaptor.forClass(SendMessage.class);
        verify(telegram, atLeastOnce()).execute(all.capture());
        assertEquals(1, all.getAllValues().stream().filter(m -> m.getText().contains("Напоминаем")).count());
    }

    @Test void onlyAdminSeesConfirmedSchedule() {
        var id = confirmed();
        submit("Анна", "10:00");
        String command = "/schedule " + day(0);
        say(command);
        assertFalse(sent.getLast().getText().contains("Анна"));
        var update = input(command, 991L);
        update.getMessage().setFrom(new User(991L, "Админ", false));
        update.getMessage().setChat(new Chat(991L, "private"));
        update.setUpdateId((int) (uid % Integer.MAX_VALUE));
        bot.consume(update);
        String agenda = sent.getLast().getText();
        assertTrue(agenda.contains("15:00–17:00 · Анна · №" + id));
        assertFalse(agenda.contains("10:00"));
        assertFalse(agenda.contains(PHONE));
        assertTrue(decisions.agenda("/schedule 31.02.2030").contains("существующую"));
    }

    @Test void repeatingTheSameVisitIsNotAMove() {
        var id = confirmed();
        say("Перенести №" + id, day(0), "15:00", "Да");
        assertEquals(1, mine().size());
        assertEquals(CONFIRMED, get(id).getStatus());
        assertTrue(sent.getLast().getText().contains("не изменились"));
    }

    @Test void pendingMoveAndConcurrentWithdrawalCannotLeaveTwoConfirmedVisits() throws Exception {
        var id = confirmed();
        var replacement = move(id);
        var owner = user();
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var start = new java.util.concurrent.CyclicBarrier(2);
            var approval = executor.submit(() -> { start.await(); return decisions.confirmRequest(replacement); });
            var cancel = executor.submit(() -> { start.await(); return decisions.withdraw(owner, id); });
            approval.get();
            cancel.get();
        }
        var original = get(id);
        var newer = get(replacement);
        assertEquals(CANCELLED, original.getStatus());
        if (original.isWithdrawn()) {
            assertTrue(newer.isWithdrawn());
            assertEquals(CANCELLED, newer.getStatus());
        } else {
            assertEquals(replacement, original.getReplacedBy());
            assertEquals(CONFIRMED, newer.getStatus());
        }
    }
}
