package com.cuper.telegramaibot.handler.command;

import com.cuper.telegramaibot.service.StudioCatalog;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;


@Service
public class StartCommand implements BotCommand {
    private final StudioCatalog catalog;

    public StartCommand(StudioCatalog catalog) { this.catalog = catalog; }

    @Override
    public List<String> getAliases() {
        return List.of(
                "/start",
                "🏠 Главная"
        );
    }

    @Override
    public String execute(Update update) {

        return catalog.settings().getGreeting();
    }
}
