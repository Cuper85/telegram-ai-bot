package com.cuper.telegramaibot.handler.command;

import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.service.ChatMessageService;
import com.cuper.telegramaibot.service.UserService;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;

import java.util.List;


@Service
public class NewDialogCommand implements BotCommand {

    private final ChatMessageService chatMessageService;
    private final UserService userService;

    public NewDialogCommand(ChatMessageService chatMessageService, UserService userService) {
        this.chatMessageService = chatMessageService;
        this.userService = userService;
    }

    @Override
    public List<String> getAliases() {
        return List.of("/newDialog", "💬 Новый диалог");
    }

    @Override
    public String execute(Update update) {

        User tgUser =
                update.getMessage().getFrom();

        BotUser user = userService.registerOrUpdateUser(
                tgUser.getId(),
                tgUser.getUserName(),
                tgUser.getFirstName(),
                tgUser.getLastName(),
                tgUser.getLanguageCode()
        );

        chatMessageService.clearHistory(user);

        return "Начинаем новый диалог! 😊 История предыдущей переписки очищена.";
    }
}
