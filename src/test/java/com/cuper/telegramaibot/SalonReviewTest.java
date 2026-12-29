package com.cuper.telegramaibot;

import com.cuper.telegramaibot.bot.TelegramBot;
import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.*;
import com.cuper.telegramaibot.service.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
class SalonReviewTest {
    @MockitoBean TelegramBotsLongPollingApplication polling;
    @MockitoBean TelegramClient telegram;
    @MockitoBean GeminiAIService ai;
    @Autowired TelegramBot bot;
    @Autowired BookingRequestRepository requests;
    @Autowired BookingDraftRepository drafts;
    @Autowired UserRepository users;
    @Autowired ChatMessageService messages;

    private static final AtomicLong SEQUENCE = new AtomicLong(System.currentTimeMillis());
    private final long uid = SEQUENCE.incrementAndGet();
    private final List<SendMessage> sent = new java.util.concurrent.CopyOnWriteArrayList<>();
    private int updateId;
    private static final String PHONE = "+70000000000";
    private static final String TOMORROW = LocalDate.now(ZoneId.of("Europe/Moscow")).plusDays(1)
            .format(DateTimeFormatter.ofPattern("dd.MM.uuuu"));

    @BeforeEach void offline() throws TelegramApiException {
        when(ai.ask(anyList())).thenReturn("Ответ модели");
        doAnswer(call -> {
            sent.add(call.getArgument(0));
            return new Message();
        }).when(telegram).execute(any(SendMessage.class));
    }

    private Update input(String text, long chatId) {
        var m = new Message();
        m.setFrom(new User(uid, "Тест", false));
        m.setChat(new Chat(chatId, chatId == uid ? "private" : "group"));
        m.setText(text);
        m.setMessageId(++updateId);
        var u = new Update();
        u.setUpdateId(updateId);
        u.setMessage(m);
        return u;
    }

    private void say(String... inputs) {
        for (String line : inputs) bot.consume(input(line, uid));
    }

    private BotUser user() { return users.findByTelegramId(uid).orElseThrow(); }
    private BookingDraft draft() { return drafts.findByUser(user()).orElseThrow(); }
    private List<BookingRequest> mine() {
        return requests.findAll().stream()
                .filter(r -> r.getUser().getTelegramId().equals(uid)).toList();
    }
    private void form() { say("Хочу записаться", "Тест", PHONE, "2", TOMORROW, "15:00"); }
    private void click(long actor, String action, Long id) {
        var cb = new CallbackQuery();
        cb.setFrom(new User(actor, "Тест", false));
        cb.setId("callback-" + ++updateId);
        cb.setData("booking:" + action + ":" + id);
        var update = new Update();
        update.setUpdateId(updateId);
        update.setCallbackQuery(cb);
        bot.consume(update);
    }

    @Test void happyPathWithRepeatedAdminClick() {
        form();
        say("Да");
        assertTrue(drafts.findByUser(user()).isEmpty());
        assertEquals(1, mine().size());
        var r = mine().getFirst();
        assertEquals(BookingRequest.BookingStatus.WAITING_CONFIRMATION, r.getStatus());
        assertEquals("Маникюр с гель-лаком", r.getService());
        assertTrue(sent.stream().anyMatch(s -> s.getChatId().equals("991")
                && s.getText().contains(PHONE) && s.getReplyMarkup() != null));
        click(991, "confirm", r.getId());
        click(991, "cancel", r.getId());
        assertEquals(BookingRequest.BookingStatus.CONFIRMED, mine().getFirst().getStatus());
        assertEquals(1, sent.stream().filter(s -> s.getText().contains("подтверждена администратором")).count());
        verifyNoInteractions(ai);
    }

    @Test void ordinaryQuestionUsesAiAndSavesAnswer() {
        say("Сколько стоит дизайн?");
        verify(ai).ask(anyList());
        assertEquals("Ответ модели", sent.getLast().getText());
        var history = messages.getHistory(user());
        assertEquals(2, history.size());
        assertEquals(ChatMessage.MessageRole.ASSISTANT, history.getLast().getRole());
        assertEquals("Ответ модели", history.getLast().getText());
        assertTrue(drafts.findByUser(user()).isEmpty());
    }

    @Test void adminCanRejectPendingRequest() {
        form();
        say("Да");
        click(991, "cancel", mine().getFirst().getId());
        assertEquals(BookingRequest.BookingStatus.CANCELLED, mine().getFirst().getStatus());
        assertTrue(sent.getLast().getText().contains("отклонена"));
    }

    @Test void onlyAdminCanDecide() {
        form();
        say("Да");
        click(uid, "confirm", mine().getFirst().getId());
        assertEquals(BookingRequest.BookingStatus.WAITING_CONFIRMATION, mine().getFirst().getStatus());
    }

    @Test void noAtReviewDiscardsDraft() {
        form();
        say("Нет");
        assertTrue(mine().isEmpty());
        assertTrue(drafts.findByUser(user()).isEmpty());
        assertFalse(sent.stream().anyMatch(s -> s.getChatId().equals("991")));
    }

    @Test void invalidEntriesKeepTheirStep() {
        say("Хочу записаться", "Тест", "12");
        assertEquals(BookingDraft.BookingStep.PHONE, draft().getCurrentStep());
        say(PHONE, "12");
        assertEquals(BookingDraft.BookingStep.SERVICE, draft().getCurrentStep());
        say("2", "01.01.2000");
        assertEquals(BookingDraft.BookingStep.DATE, draft().getCurrentStep());
        say(TOMORROW, "02:00");
        assertEquals(BookingDraft.BookingStep.TIME, draft().getCurrentStep());
        verifyNoInteractions(ai);
    }

    @Test void noBookingFieldsInNextAiRequest() {
        form();
        say("Да", "Сколько стоит дизайн?");
        org.mockito.ArgumentCaptor<List<ChatMessage>> history = org.mockito.ArgumentCaptor.captor();
        verify(ai).ask(history.capture());
        long phones = history.getValue().stream().filter(m -> m.getText().contains(PHONE)).count();
        assertEquals(0L, phones, "Messages containing the booking phone in the model input");
    }

    @Test void groupMessagesDoNotContinuePrivateForms() {
        say("Хочу записаться", "Тест", PHONE, "2", TOMORROW);
        bot.consume(input("15:00", -44L));
        assertFalse(sent.stream().anyMatch(s -> "-44".equals(s.getChatId()) && s.getText().contains(PHONE)),
                "A group reply includes data from a private form");
        assertEquals(BookingDraft.BookingStep.TIME, draft().getCurrentStep());
    }

    @Test void deliveryFailureDoesNotClaimSuccess() throws TelegramApiException {
        form();
        doThrow(new TelegramApiException("simulated admin delivery failure"))
                .when(telegram).execute(argThat((SendMessage msg) -> "991".equals(msg.getChatId())));
        say("Да");
        assertEquals(1, mine().size());
        assertTrue(drafts.findByUser(user()).isEmpty());
        assertFalse(sent.getLast().getText().contains("передана администратору"),
                "Bot reported successful delivery after Telegram failed");
    }

    @Test void aiOutageStillGivesUserGuidance() {
        when(ai.ask(anyList())).thenThrow(new IllegalStateException("simulated model outage"));
        assertDoesNotThrow(() -> say("Сколько стоит дизайн?"));
        assertFalse(sent.isEmpty());
        assertFalse(sent.getLast().getText().isBlank());
        assertFalse(sent.getLast().getText().contains("simulated"));
    }

    @Test void invalidCalendarDayIsRejected() {
        say("Хочу записаться", "Тест", PHONE, "2", "31.02.2030");
        assertNull(draft().getDesiredDate());
        assertEquals(BookingDraft.BookingStep.DATE, draft().getCurrentStep());
    }

    @Test void expiredDraftCannotBeSubmitted() {
        form();
        var d = draft();
        d.setDesiredDate(LocalDate.now().minusDays(1)); // simulate the user returning later
        drafts.save(d);
        say("Да");
        assertTrue(mine().isEmpty(), "Outdated request accepted");
    }

    @Test void newDialogStopsOldForm() {
        say("Хочу записаться", "Тест", "💬 Новый диалог");
        assertTrue(messages.getHistory(user()).isEmpty());
        say("Сколько стоит дизайн?");
        assertFalse(sent.getLast().getText().contains("проверьте номер"),
                "Bot still expects a phone after starting a new dialog");
    }

    @Test void canStopHalfway() {
        say("Хочу записаться", "Тест", "/cancel");
        assertTrue(drafts.findByUser(user()).isEmpty());
        assertTrue(mine().isEmpty());
    }

    @Test void simpleBookingWordStartsRealWorkflow() {
        say("Записаться");
        assertTrue(drafts.findByUser(user()).isPresent());
        verifyNoInteractions(ai);
    }

    @Test void negativeIntentDoesNotStartBooking() {
        say("Не хочу записаться, просто уточняю цену");
        assertTrue(drafts.findByUser(user()).isEmpty());
    }

    @Test void redeliveredUpdateDoesNotBecomeClientName() {
        Update repeated = input("Хочу записаться", uid);
        bot.consume(repeated);
        assertEquals(BookingDraft.BookingStep.NAME, draft().getCurrentStep());
        bot.consume(repeated);
        assertNull(draft().getClientName());
        assertEquals(BookingDraft.BookingStep.NAME, draft().getCurrentStep());
    }

    @Test void redeliveredYesDoesNotTriggerAnExtraAnswer() {
        form();
        Update yes = input("Да", uid);
        bot.consume(yes);
        int before = sent.size();
        bot.consume(yes);
        assertEquals(1, mine().size());
        assertEquals(before, sent.size());
        verifyNoInteractions(ai);
    }

    @Autowired com.cuper.telegramaibot.handler.DialogRouter router;
    @Autowired BookingDelivery delivery;
    @Autowired BookingRequestService decisions;
    @Autowired org.springframework.transaction.support.TransactionTemplate transaction;
    @Autowired ChatMessageRepository chatRows;

    @Test void failedNotificationCanBeRecoveredOnce() throws TelegramApiException {
        form();
        doThrow(new TelegramApiException("simulated failure")).doAnswer(call -> {
            sent.add(call.getArgument(0));
            return new Message();
        }).when(telegram).execute(argThat((SendMessage msg) -> "991".equals(msg.getChatId())));
        say("Да");
        var row = mine().getFirst();
        assertEquals(1, row.getAttempts());
        assertNotNull(row.getNotifyAt());
        row.queueNotification(Instant.EPOCH);
        requests.save(row);
        delivery.retryPending();
        delivery.retryPending();
        assertNull(mine().getFirst().getNotifyAt());
        assertEquals(1, sent.stream().filter(m -> "991".equals(m.getChatId())).count());
    }

    @Test void rollbackKeepsDraftAndSuppressesAdminMessage() {
        form();
        var yes = input("Да", uid);
        transaction.executeWithoutResult(s -> {
            router.route(yes);
            assertTrue(drafts.findByUser(user()).isEmpty());
            s.setRollbackOnly();
        });
        assertTrue(mine().isEmpty());
        assertNotNull(draft());
        assertFalse(sent.stream().anyMatch(m -> "991".equals(m.getChatId())));
        bot.consume(yes);
        assertEquals(1, mine().size());
    }

    @Test void twoConcurrentDecisionsSendOneResult() throws Exception {
        form();
        say("Да");
        var id = mine().getFirst().getId();
        sent.clear();
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> decisions.confirmRequest(id));
            var second = executor.submit(() -> decisions.cancelRequest(id));
            var replies = List.of(first.get(), second.get());
            assertEquals(1, replies.stream().filter(s -> s.contains("уже обработана")).count());
        }
        assertEquals(1, sent.size());
        assertNull(mine().getFirst().getNotifyAt());
    }

    @Test void oldHistoryIsIsolatedAndNewContextIsBounded() {
        say("/start");
        var person = user();
        for (int i = 0; i < 15; i++) messages.save(person, ChatMessage.MessageRole.USER, "Вопрос " + i);
        chatRows.save(new ChatMessage(person, ChatMessage.MessageRole.USER, PHONE));
        var context = messages.getHistory(person);
        assertEquals(12, context.size());
        assertEquals("Вопрос 3", context.getFirst().getText());
        assertEquals("Вопрос 14", context.getLast().getText());
        assertTrue(context.stream().noneMatch(m -> m.getText().contains(PHONE)));
    }

    @Test void blankModelResponseGuidesToManualBooking() {
        when(ai.ask(anyList())).thenReturn("  ");
        say("Есть ли парковка?");
        assertTrue(sent.getLast().getText().contains("Записаться"));
        say("/book", "Тест", PHONE, "1", "Завтра", "13:00", "Назад", "16:00", "Да", "Мои заявки");
        assertEquals(LocalTime.of(16, 0), mine().getFirst().getDesiredTime());
        assertTrue(sent.getLast().getText().contains("ожидает"));
    }

    @Test void adminCannotConfirmExpiredRequest() {
        form();
        say("Да");
        var r = mine().getFirst();
        r.setDesiredDate(LocalDate.now().minusDays(1));
        requests.save(r);
        click(991, "confirm", r.getId());
        assertEquals(BookingRequest.BookingStatus.WAITING_CONFIRMATION, mine().getFirst().getStatus());
    }

    @Test void naturalBookingRequestUsesTheForm() {
        say("Здравствуйте, я хочу записаться на маникюр");
        assertEquals(BookingDraft.BookingStep.NAME, draft().getCurrentStep());
        verifyNoInteractions(ai);
    }

    @Test void clientDecisionIsRetriedWithoutChangingTheNextKeyboard() throws TelegramApiException {
        form();
        say("Да");
        var row = mine().getFirst();
        sent.clear();
        doThrow(new TelegramApiException("simulated client delivery failure")).doAnswer(call -> {
            sent.add(call.getArgument(0));
            return new Message();
        }).when(telegram).execute(any(SendMessage.class));
        click(991, "confirm", row.getId());
        var pending = mine().getFirst();
        assertNotNull(pending.getNotifyAt());
        assertEquals(BookingRequest.BookingStatus.CONFIRMED, pending.getStatus());
        say("/book");
        pending.queueNotification(Instant.EPOCH);
        requests.save(pending);
        delivery.retryPending();
        assertNull(mine().getFirst().getNotifyAt());
        assertTrue(sent.getLast().getText().contains("подтверждена администратором"));
        assertNull(sent.getLast().getReplyMarkup());
        assertEquals(BookingDraft.BookingStep.NAME, draft().getCurrentStep());
    }
}
