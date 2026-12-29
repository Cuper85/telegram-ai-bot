package com.cuper.telegramaibot.handler.command;

import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.service.BookingDraftService;
import com.cuper.telegramaibot.service.ChatMessageService;
import com.cuper.telegramaibot.service.UserService;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;


@Service
public class NewDialogCommand implements BotCommand {

    private final ChatMessageService chatMessageService;
    private final UserService userService;

    private final BookingDraftService drafts;

    public NewDialogCommand(BookingDraftService drafts, ChatMessageService chatMessageService, UserService userService) {
        this.drafts = drafts;
        this.chatMessageService = chatMessageService;
        this.userService = userService;
    }

    @Override
    public List<String> getAliases() {
        return List.of("/newDialog", "/newdialog", "💬 Новый диалог");
    }

    @Override
    public String execute(Update update) {

        BotUser user = userService.findByTelegramId(update.getMessage().getFrom().getId()).orElseThrow();

        chatMessageService.clearHistory(user);
        drafts.deleteByUser(user);

        return "Начинаем новый диалог! 😊 История и черновик очищены. Поданные заявки сохранены.";
    }
}
