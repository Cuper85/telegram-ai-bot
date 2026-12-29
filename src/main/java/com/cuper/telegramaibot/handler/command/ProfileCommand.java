package com.cuper.telegramaibot.handler.command;

import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;


@Service
public class ProfileCommand implements BotCommand {

    @Override
    public List<String> getAliases() {
        return List.of(
                "/profile",
                "👤 Профиль"
        );
    }

    @Override
    public String execute(Update update) {

        return "Профиль";
    }
}
