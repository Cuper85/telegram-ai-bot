package com.cuper.telegramaibot;

import com.cuper.telegramaibot.service.GeminiAIService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;


public class GeminiAIServiceTest {

    @Test
    void shouldReceiveResponseFromGemini() {

        GeminiAIService aiService = new GeminiAIService();

        String response = aiService.ask(java.util.List.of());

        assertNotNull(response);
        assertFalse(response.isBlank());

        System.out.println("Gemini response:");
        System.out.println(response);
    }
}
