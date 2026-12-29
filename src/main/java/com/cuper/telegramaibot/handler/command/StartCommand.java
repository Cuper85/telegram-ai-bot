package com.cuper.telegramaibot.handler.command;

import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;


@Service
public class StartCommand implements BotCommand {

    @Override
    public List<String> getAliases() {
        return List.of(
                "/start",
                "🏠 Главная"
        );
    }

    @Override
    public String execute(Update update) {

        return "Здравствуйте! 🌙 Я помощник Luna Nail Studio. Подскажу цены и помогу оставить заявку. Время визита подтвердит администратор.";
    }
}
