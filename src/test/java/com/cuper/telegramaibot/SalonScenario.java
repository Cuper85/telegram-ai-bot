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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
abstract class SalonScenario {
    @MockitoBean TelegramBotsLongPollingApplication polling;
    @MockitoBean TelegramClient telegram;
    @MockitoBean GeminiAIService ai;
    @Autowired TelegramBot bot;
    @Autowired BookingRequestRepository requests;
    @Autowired BookingDraftRepository drafts;
    @Autowired UserRepository users;
    @Autowired ChatMessageService messages;

    static final AtomicLong SEQUENCE = new AtomicLong(System.currentTimeMillis());
    final long uid = SEQUENCE.incrementAndGet();
    final List<SendMessage> sent = new java.util.concurrent.CopyOnWriteArrayList<>();
    int updateId;
    static final String PHONE = "+70000000000";
    static final String TOMORROW = LocalDate.now(ZoneId.of("Europe/Moscow")).plusDays(1)
            .format(DateTimeFormatter.ofPattern("dd.MM.uuuu"));

    @BeforeEach void offline() throws TelegramApiException {
        when(ai.ask(anyList())).thenReturn("Ответ модели");
        doAnswer(call -> {
            sent.add(call.getArgument(0));
            return new Message();
        }).when(telegram).execute(any(SendMessage.class));
    }

    // A confirmed appointment would otherwise block the same slot in the next test.
    @AfterEach void releaseTestAppointments() {
        requests.deleteAll(mine());
    }

    Update input(String text, long chatId) {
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

    void say(String... inputs) {
        for (String line : inputs) bot.consume(input(line, uid));
    }

    BotUser user() { return users.findByTelegramId(uid).orElseThrow(); }
    BookingDraft draft() { return drafts.findByUser(user()).orElseThrow(); }
    List<BookingRequest> mine() {
        return users.findByTelegramId(uid)
                .map(u -> requests.findByUserOrderByIdDesc(u, org.springframework.data.domain.Pageable.unpaged()))
                .orElse(List.of());
    }
    void form() { say("Хочу записаться", "Тест", PHONE, "2", TOMORROW, "15:00"); }
    void click(long actor, String action, Long id) {
        var cb = new CallbackQuery();
        cb.setFrom(new User(actor, "Тест", false));
        cb.setId("callback-" + ++updateId);
        cb.setData("booking:" + action + ":" + id);
        var update = new Update();
        update.setUpdateId(updateId);
        update.setCallbackQuery(cb);
        bot.consume(update);
    }

}
