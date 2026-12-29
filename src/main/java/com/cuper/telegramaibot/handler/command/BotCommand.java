package com.cuper.telegramaibot.handler.command;

import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;


public interface BotCommand {

    List<String> getAliases();

    String execute(Update update);
}
