package com.cuper.telegramaibot;

import com.cuper.telegramaibot.service.ChatMessageService;
import com.cuper.telegramaibot.service.GeminiAIService;
import org.junit.jupiter.api.Test;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class GeminiAIServiceTest {
    @Test void noKeyRequiresNoNetwork() {
        assertEquals("", new GeminiAIService("", "offline", org.mockito.Mockito.mock(com.cuper.telegramaibot.service.StudioCatalog.class)).ask(List.of()));
    }

    @Test void removeContactsBeforePersistingHistory() {
        String text = ChatMessageService.sanitize("мой +7 (000) 000-00-00, a@example.invalid и @user");
        assertFalse(text.contains("000"));
        assertFalse(text.contains("@"));
        assertEquals(800, ChatMessageService.sanitize("я".repeat(2000)).length());
    }
}
