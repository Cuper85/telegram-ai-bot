package com.cuper.telegramaibot.handler;

import com.cuper.telegramaibot.handler.command.BotCommand;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Service
public class CommandHandler {

    private final Map<String, BotCommand> commands;

    public CommandHandler(List<BotCommand> botCommands) {

        commands = new HashMap<>();

        for (BotCommand command : botCommands) {

            for (String alias : command.getAliases()) {
                commands.put(alias, command);
            }
        }
    }

    public String handle(Update update) {

        String commandText = update.getMessage().getText();

        BotCommand command = commands.get(commandText);

        if (command == null) {
            return "Неизвестная команда.";
        }

        return command.execute(update);
    }

    public boolean isCommand(String text) {
        return commands.containsKey(text);
    }
}



















//@Service
//public class CommandHandler {
//
//    private final StartCommand startCommand;
//    private final HelpCommand helpCommand;
//
//    public CommandHandler(StartCommand startCommand, HelpCommand helpCommand) {
//        this.startCommand = startCommand;
//        this.helpCommand = helpCommand;
//    }
//
//    public String handle(Update update) {
//
//        String command = update.getMessage().getText();
//
//        return switch (command) {
//
//            case "/start" -> startCommand.execute(update);
//
//            case "/help" -> helpCommand.execute(update);
//
//            default -> "Неизвестная команда.";
//
//        };
//    }
//}