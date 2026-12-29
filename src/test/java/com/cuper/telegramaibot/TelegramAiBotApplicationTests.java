package com.cuper.telegramaibot;

import com.cuper.telegramaibot.service.GeminiAIService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.generics.TelegramClient;

@ActiveProfiles("test")
@SpringBootTest
class TelegramAiBotApplicationTests {
    @MockitoBean TelegramBotsLongPollingApplication polling;
    @MockitoBean TelegramClient telegram;
    @MockitoBean GeminiAIService ai;

    @Test void contextLoads() {}
}
