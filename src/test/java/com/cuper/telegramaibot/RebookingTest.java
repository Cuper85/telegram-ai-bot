package com.cuper.telegramaibot;

import com.cuper.telegramaibot.entity.BookingDraft.BookingStep;
import com.cuper.telegramaibot.entity.BookingRequest;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.cuper.telegramaibot.entity.BookingDraft.BookingStep.*;
import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;

class RebookingTest extends SalonScenario {
    private final LocalDate day = LocalDate.parse(TOMORROW, DateTimeFormatter.ofPattern("dd.MM.uuuu"));

    private long submit(String service, String time) {
        say("/book", "Тест", PHONE, service, "Анна", TOMORROW, time, "Да");
        return mine().getFirst().getId();
    }

    private List<InlineKeyboardButton> options() {
        var board = (InlineKeyboardMarkup) sent.getLast().getReplyMarkup();
        return board.getKeyboard().stream().flatMap(Collection::stream).toList();
    }

    private List<String> labels() {
        return options().stream().map(InlineKeyboardButton::getText).toList();
    }

    private String button(String label) {
        return options().stream().filter(k -> k.getText().equals(label)).findFirst().orElseThrow().getCallbackData();
    }

    private void choose(long actor, String data) {
        var cb = new CallbackQuery();
        cb.setFrom(new User(actor, "Тест", false));
        cb.setMessage(input("", actor).getMessage());
        cb.setId("choice-" + ++updateId);
        cb.setData(data);
        var update = new Update();
        update.setUpdateId(updateId);
        update.setCallbackQuery(cb);
        bot.consume(update);
    }

    private List<String> replyKeys() {
        var board = (ReplyKeyboardMarkup) sent.getLast().getReplyMarkup();
        return board.getKeyboard().stream().flatMap(Collection::stream).map(b -> b.getText()).toList();
    }

    private void occupy(int hour) {
        var row = new BookingRequest(user(), "Тест", PHONE, "Маникюр без покрытия", day, LocalTime.of(hour, 0));
        row.setSpecialist("Анна");
        row.setStatus(CONFIRMED);
        requests.save(row);
    }

    @Test void sameDayKeepsDetailsAndRequiresTwoDecisions() {
        long first = submit("1", "16:00");
        click(991, "cancel", first);
        assertTrue(labels().containsAll(List.of("17:00", "18:00", "20:00", "Выбрать другой день")));
        assertFalse(labels().contains("16:00"));
        var times = labels().subList(0, labels().size() - 1);
        assertEquals(20, times.size());
        assertEquals(times.stream().sorted().toList(), times);
        assertEquals("10:00", times.getFirst());
        assertTrue(drafts.findByUser(user()).isEmpty());
        var offer = button("17:00");
        choose(uid, offer);
        assertEquals(CONFIRMATION, draft().getCurrentStep());
        assertEquals("Анна", draft().getSpecialist());
        assertEquals(PHONE, draft().getPhone());
        assertEquals(day, draft().getDesiredDate());
        assertEquals(LocalTime.of(17, 0), draft().getDesiredTime());
        assertEquals(1, mine().size());
        say("Да");
        var next = mine().getFirst();
        assertEquals(WAITING_CONFIRMATION, next.getStatus());
        choose(uid, offer);
        assertTrue(drafts.findByUser(user()).isEmpty());
        click(991, "confirm", next.getId());
        assertEquals(CONFIRMED, mine().getFirst().getStatus());
        assertEquals(CANCELLED, mine().getLast().getStatus());
        verifyNoInteractions(ai);
    }

    @Test void ignoresOccupiedAndRepeatedlyDeclinedTimes() {
        say("/start");
        occupy(19);
        long first = submit("2", "16:00");
        click(991, "cancel", first);
        assertFalse(labels().contains("20:00"));
        assertFalse(labels().contains("19:00"));
        assertTrue(labels().contains("17:00"));
        choose(uid, button("17:00"));
        say("Да");
        click(991, "cancel", mine().getFirst().getId());
        assertFalse(labels().contains("16:00"));
        assertFalse(labels().contains("17:00"));
        choose(uid, button("15:30"));
        say("Назад");
        assertEquals(TIME, draft().getCurrentStep());
        assertFalse(replyKeys().contains("16:00"));
        assertFalse(replyKeys().contains("17:00"));
        assertTrue(replyKeys().contains("15:30"));
    }

    @Test void exactGapBetweenVisitsDoesNotRequireChangingDates() {
        long first = submit("2", "16:00");
        for (int h = 10; h < 16; h++) occupy(h);
        for (int h : new int[]{16, 19}) {
            var busy = new BookingRequest(user(), "Тест", PHONE, "Маникюр без покрытия", day, LocalTime.of(h, 15));
            busy.setSpecialist("Анна");
            busy.setStatus(CONFIRMED);
            requests.save(busy);
        }
        click(991, "cancel", first);
        assertEquals(List.of("17:15", "Выбрать другой день"), labels());
        choose(uid, button("17:15"));
        assertEquals(CONFIRMATION, draft().getCurrentStep());
    }

    @Test void refreshesWhenAProposedSlotWasTaken() {
        long first = submit("2", "16:00");
        click(991, "cancel", first);
        var offer = button("17:00");
        occupy(18);
        choose(uid, offer);
        assertEquals(TIME, draft().getCurrentStep());
        assertTrue(sent.getLast().getText().contains("уже недоступно"));
        assertFalse(replyKeys().contains("17:00"));
        assertTrue(replyKeys().contains("19:00"));
        assertEquals(2, mine().size());
    }

    @Test void fullDayStillAllowsAnotherDateWithoutRetypingContact() {
        long first = submit("2", "16:00");
        for (int h = 10; h < 21; h++) occupy(h);
        click(991, "cancel", first);
        assertEquals(List.of("Выбрать другой день"), labels());
        choose(uid, button("Выбрать другой день"));
        assertEquals(DATE, draft().getCurrentStep());
        assertEquals("Анна", draft().getSpecialist());
        assertEquals(PHONE, draft().getPhone());
        say(day.plusDays(1).format(DateTimeFormatter.ofPattern("dd.MM.uuuu")), "16:00", "Да");
        assertEquals(day.plusDays(1), mine().getFirst().getDesiredDate());
    }

    @Test void anotherUserCannotAccessDetailsAndNewDraftIsNeverOverwritten() {
        long first = submit("1", "16:00");
        click(991, "cancel", first);
        var offer = button("17:00");
        var count = sent.size();
        choose(uid + 1000, offer);
        choose(uid, "retry:9999999999999999999:17:00");
        assertEquals(count, sent.size());
        assertTrue(drafts.findByUser(user()).isEmpty());
        say("/book", "Арина");
        choose(uid, offer);
        assertEquals(BookingStep.PHONE, draft().getCurrentStep());
        assertEquals("Арина", draft().getClientName());
    }

    @Test void rejectedMoveCanBeRetriedWhileOriginalStaysBooked() {
        long original = submit("1", "13:00");
        click(991, "confirm", original);
        say("Перенести №" + original, TOMORROW, "16:00", "Да");
        var rejected = mine().getFirst().getId();
        click(991, "cancel", rejected);
        assertTrue(sent.getLast().getText().contains("Прежняя запись"));
        choose(uid, button("17:00"));
        assertEquals(original, draft().getOriginalId());
        say("Да");
        assertEquals(CONFIRMED, mine().getLast().getStatus());
        click(991, "confirm", mine().getFirst().getId());
        assertEquals(mine().getFirst().getId(), mine().getLast().getReplacedBy());
    }
}
