package com.cuper.telegramaibot.handler.command;

import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;


@Service
public class HelpCommand implements BotCommand {

    @Override
    public List<String> getAliases() {
        return List.of(
                "/help",
                "ℹ️ Помощь"
        );
    }

    @Override
    public String execute(Update update) {
        return """
            Доступные команды:
            /start - начать работу
            /book — оставить заявку или вернуться к анкете
            /services — услуги и цены
            /back — предыдущий шаг
            /cancel — удалить черновик
            /requests — заявки, перенос и отмена визита
            /newDialog — удалить историю и черновик
            /help — помощь
            """;
    }
}
