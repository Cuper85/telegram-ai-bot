package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.entity.ChatMessage;
import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.Part;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GeminiAIService implements AIService {
    private final String model;
    private final Client client;

    private static final String RULES = """
            Ты консультант Luna Nail Studio в Москве. Дружелюбно и кратко отвечай на языке клиента.
            Студия работает ежедневно с 10:00 до 21:00. Анна занимается маникюром и гель-лаком,
            Мария — маникюром и дизайном, Екатерина — укреплением и сложными покрытиями.
            Не выдумывай услуги, цены, акции, адрес или контакты. Если данных нет, предложи уточнить
            их у администратора. Не собирай имя и телефон, не оформляй и не подтверждай заявки.
            По вопросам записи направляй к кнопке «Записаться». Расписание тебе недоступно.
            Время согласует администратор. Перечень услуг:
            """ + SalonCatalog.menu();

    public GeminiAIService(@Value("${gemini.key:}") String key, @Value("${gemini.model}") String model) {
        this.model = model;
        this.client = key.isBlank() ? null : Client.builder().apiKey(key)
                .httpOptions(HttpOptions.builder().timeout(8000).build()).build();
    }

    @Override
    public String ask(List<ChatMessage> history) {
        if (client == null || history.isEmpty()) return "";
        var messages = history.stream().map(m -> Content.builder()
                .role(m.getRole() == ChatMessage.MessageRole.USER ? "user" : "model")
                .parts(Part.fromText(m.getText())).build()).toList();
        var config = GenerateContentConfig.builder().maxOutputTokens(512)
                .systemInstruction(Content.fromParts(Part.fromText(RULES))).build();
        return client.models.generateContent(model, messages, config).text();
    }

    @PreDestroy
    void close() {
        if (client != null) client.close();
    }
}
