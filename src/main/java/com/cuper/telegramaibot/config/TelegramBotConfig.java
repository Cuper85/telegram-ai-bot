package com.cuper.telegramaibot.config;

import com.cuper.telegramaibot.bot.TelegramBot;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;


@Configuration
public class TelegramBotConfig {

    private final TelegramBot telegramBot;
    private final TelegramBotProperties properties;

    public TelegramBotConfig(TelegramBot telegramBot, TelegramBotProperties properties) {
        this.telegramBot = telegramBot;
        this.properties = properties;
    }

    @Bean(destroyMethod = "close")
    public TelegramBotsLongPollingApplication telegramBotsApplication() throws TelegramApiException {

        TelegramBotsLongPollingApplication application = new TelegramBotsLongPollingApplication();

        application.registerBot(
                properties.getToken(),
                telegramBot
        );

        return application;
    }
}
