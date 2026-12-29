package com.cuper.telegramaibot.service;

import org.springframework.beans.factory.annotation.Autowired;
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
    private final StudioCatalog catalog;
    private final String model;
    private final Client client;

    private static final String RULES = """
            Ты помощник студии. Отвечай кратко и на языке клиента.
            Не выдумывай услуги, цены, акции, адрес или контакты. Если данных нет, предложи уточнить
            их у администратора. Не собирай имя и телефон, не оформляй и не подтверждай заявки.
            По вопросам записи направляй к кнопке «Записаться». Расписание тебе недоступно.
            Время согласует администратор. Перечень услуг:
            """;

    @Autowired
    public GeminiAIService(@Value("${gemini.key:}") String key, @Value("${gemini.model}") String model, StudioCatalog catalog) {
        this.catalog = catalog;
        this.model = model;
        this.client = key.isBlank() ? null : Client.builder().apiKey(key)
                .httpOptions(HttpOptions.builder().timeout(8000).build()).build();
    }

    @Override
    public String ask(List<ChatMessage> history) {
        if (client == null || history.isEmpty()) return "";
        var settings = catalog.settings();
        if (!settings.isAssistant()) return "";
        String context = RULES + catalog.menu() + "\nСтудия — " + settings.getTitle()
                + "\nСтиль ответа — " + settings.getTone() + "\nСправочная информация\n" + settings.getInformation();
        var messages = history.stream().map(m -> Content.builder()
                .role(m.getRole() == ChatMessage.MessageRole.USER ? "user" : "model")
                .parts(Part.fromText(m.getText())).build()).toList();
        var config = GenerateContentConfig.builder().maxOutputTokens(512)
                .systemInstruction(Content.fromParts(Part.fromText(context))).build();
        return client.models.generateContent(model, messages, config).text();
    }

    @PreDestroy
    void close() {
        if (client != null) client.close();
    }
}
