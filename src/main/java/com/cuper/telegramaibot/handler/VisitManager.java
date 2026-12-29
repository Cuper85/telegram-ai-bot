package com.cuper.telegramaibot.handler;

import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.keyboard.MainKeyboard;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import com.cuper.telegramaibot.service.BookingConversationHandler;
import com.cuper.telegramaibot.service.BookingDraftService;
import com.cuper.telegramaibot.service.BookingRequestService;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.*;
import static com.cuper.telegramaibot.keyboard.MainKeyboard.*;

@Component
public class VisitManager {
    private static final Pattern ACTION = Pattern.compile("(перенести|отменить|да, отменить) №([0-9]{1,18})");
    private static final Pattern PAGE = Pattern.compile("мои заявки · ([0-9]{1,6})");
    private final BookingRequestService requests;
    private final BookingRequestRepository rows;
    private final BookingDraftService drafts;
    private final BookingConversationHandler booking;
    private final MainKeyboard keyboard;
    private final Clock clock;

    public VisitManager(BookingRequestService requests, BookingRequestRepository rows, BookingDraftService drafts,
                        BookingConversationHandler booking, MainKeyboard keyboard, Clock clock) {
        this.requests = requests;
        this.rows = rows;
        this.drafts = drafts;
        this.booking = booking;
        this.keyboard = keyboard;
        this.clock = clock;
    }

    public DialogRouter.Reply handle(BotUser user, String action, BookingDraft draft) {
        if (action.equals("мои заявки") || action.equals("/requests")) return page(user, 0);
        var pages = PAGE.matcher(action);
        if (pages.matches()) return page(user, Math.max(0, Integer.parseInt(pages.group(1)) - 1));
        var command = ACTION.matcher(action);
        if (!command.matches()) return null;
        long id = Long.parseLong(command.group(2));
        String verb = command.group(1);
        if (verb.equals("да, отменить")) {
            String result = requests.withdraw(user, id);
            if (draft != null && Long.valueOf(id).equals(draft.getOriginalId())) {
                drafts.deleteByUser(user);
                draft = null;
            }
            return new DialogRouter.Reply(user, result, keyboard.create(draft));
        }
        var visit = rows.findById(id).orElse(null);
        if (!requests.canWithdraw(visit, user)) {
            return new DialogRouter.Reply(user, "Заявка недоступна.", keyboard.create(draft));
        }
        if (verb.equals("отменить")) {
            String note = visit.getStatus() == CONFIRMED ? " Связанный запрос на перенос тоже отменится." : "";
            return new DialogRouter.Reply(user, requests.description(visit) + "\n\nОтменить заявку?" + note,
                    markup(List.of(row("Да, отменить №" + id), row("Мои заявки"))));
        }
        if (draft != null) {
            return new DialogRouter.Reply(user, "Завершите открытую анкету или закройте её командой /cancel.",
                    keyboard.create(draft));
        }
        if (visit.getStatus() != CONFIRMED || rows.findByOriginalIdAndStatus(id, WAITING_CONFIRMATION).isPresent()) {
            return new DialogRouter.Reply(user, "Перенос сейчас недоступен. Проверьте «Мои заявки».", keyboard.create(null));
        }
        var move = drafts.getOrCreate(user);
        move.setOriginalId(id);
        move.setClientName(visit.getClientName());
        move.setPhone(visit.getPhone());
        move.setService(visit.getService());
        move.setSpecialist(visit.getSpecialist());
        move.setCurrentStep(BookingDraft.BookingStep.DATE);
        move.setCalendarStart(LocalDate.now(clock));
        drafts.save(move);
        return new DialogRouter.Reply(user, "Перенос визита №" + id
                + ". Прежний визит сохранится до подтверждения.\n\n" + booking.start(user), keyboard.create(move));
    }

    private DialogRouter.Reply page(BotUser user, int index) {
        var visits = requests.page(user, index);
        var keys = new ArrayList<KeyboardRow>();
        for (var visit : visits) {
            if (!requests.canWithdraw(visit, user)) continue;
            String cancel = "Отменить №" + visit.getId();
            if (visit.getStatus() == CONFIRMED
                    && rows.findByOriginalIdAndStatus(visit.getId(), WAITING_CONFIRMATION).isEmpty()) {
                keys.add(row("Перенести №" + visit.getId(), cancel));
            } else {
                keys.add(row(cancel));
            }
        }
        if (index > 0) keys.add(row("Мои заявки · " + index));
        if (visits.size() == 5 && !requests.page(user, index + 1).isEmpty()) {
            keys.add(row("Мои заявки · " + (index + 2)));
        }
        keys.add(row("Записаться", "Услуги и цены"));
        keys.add(row("Мои заявки", "💬 Новый диалог"));
        String text = visits.isEmpty() ? "У вас пока нет заявок. Нажмите «Записаться»."
                : visits.stream().map(requests::description).collect(Collectors.joining("\n\n"));
        return new DialogRouter.Reply(user, text, markup(keys));
    }
}
