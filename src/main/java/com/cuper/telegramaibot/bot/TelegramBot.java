package com.cuper.telegramaibot.bot;

import com.cuper.telegramaibot.handler.MessageHandler;
import com.cuper.telegramaibot.service.BookingCallbackHandler;
import jakarta.annotation.PreDestroy;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;
import java.util.concurrent.*;
import java.util.stream.IntStream;

@Component
public class TelegramBot implements LongPollingUpdateConsumer {
    private final MessageHandler messages;
    private final BookingCallbackHandler callbacks;
    // One ordered queue per lane. Reserve one for admin decisions, even when Gemini is slow.
    private final List<ExecutorService> lanes = IntStream.range(0, 9)
            .mapToObj(i -> Executors.newSingleThreadExecutor()).toList();
    private final Semaphore capacity = new Semaphore(256);

    public TelegramBot(MessageHandler messages, BookingCallbackHandler callbacks) {
        this.messages = messages;
        this.callbacks = callbacks;
    }

    @Override
    public void consume(List<Update> updates) {
        for (var update : updates) {
            if (!update.hasMessage() && !update.hasCallbackQuery()) continue;
            // Customer retry taps and typed replies share one ordered lane.
            var callback = update.getCallbackQuery();
            int lane = callback == null ? Math.floorMod(update.getMessage().getChatId(), 8)
                    : BookingCallbackHandler.isCustomerAction(callback) ? Math.floorMod(callback.getFrom().getId(), 8) : 8;
            capacity.acquireUninterruptibly();
            lanes.get(lane).execute(() -> {
                try {
                    consume(update);
                } catch (RuntimeException ex) {
                    LoggerFactory.getLogger(TelegramBot.class).error("Update processing failed ({})",
                            ex.getClass().getSimpleName());
                } finally {
                    capacity.release();
                }
            });
        }
    }

    public void consume(Update update) {
        if (update.hasCallbackQuery()) callbacks.handle(update.getCallbackQuery());
        else if (update.hasMessage()) messages.handle(update);
    }

    @PreDestroy
    void stop() {
        lanes.forEach(ExecutorService::shutdown);
        lanes.forEach(ExecutorService::close);
    }
}
