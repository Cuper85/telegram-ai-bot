package com.cuper.telegramaibot.bot;

import com.cuper.telegramaibot.handler.MessageHandler;
import com.cuper.telegramaibot.service.BookingCallbackHandler;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.objects.Update;


@Component
public class TelegramBot implements LongPollingSingleThreadUpdateConsumer {

    private final MessageHandler messageHandler;
    private final BookingCallbackHandler bookingCallbackHandler;

    public TelegramBot(MessageHandler messageHandler, BookingCallbackHandler bookingCallbackHandler) {
        this.messageHandler = messageHandler;
        this.bookingCallbackHandler = bookingCallbackHandler;
    }

    @Override
    public void consume(Update update) {

        if (update.hasCallbackQuery()) {
            bookingCallbackHandler.handle(update.getCallbackQuery());
            return;
        }

        if (update.hasMessage()) {
            messageHandler.handle(update);
        }
    }
}
