package com.cuper.telegramaibot.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

@Service
public class BookingCallbackHandler {

    private final BookingRequestService bookingRequestService;
    private final TelegramClient telegramClient;
    private final RebookingService rebooking;
    private final TelegramMessageSender sender;
    private final WaitlistService waitlist;
    private final CrmService crm;

    @Value("${telegram.admin-chat-id}")
    private Long adminChatId;

    public BookingCallbackHandler(BookingRequestService bookingRequestService, TelegramClient telegramClient,
                                  RebookingService rebooking, TelegramMessageSender sender, WaitlistService waitlist, CrmService crm) {
        this.crm = crm;
        this.waitlist = waitlist;
        this.rebooking = rebooking;
        this.sender = sender;
        this.bookingRequestService = bookingRequestService;
        this.telegramClient = telegramClient;
    }

    public static boolean isCustomerAction(CallbackQuery query) {
        return query.getData() != null && (query.getData().startsWith("retry:") || query.getData().startsWith("rate:") || query.getData().startsWith("wait:")) && query.getFrom() != null;
    }

    public void handle(CallbackQuery callbackQuery) {
        if (isCustomerAction(callbackQuery)) {
            Long actor = callbackQuery.getFrom().getId();
            if (callbackQuery.getMessage() == null || !actor.equals(callbackQuery.getMessage().getChatId())) {
                answerCallback(callbackQuery.getId(), "Откройте личный чат с ботом.", true);
                return;
            }
            if (callbackQuery.getData().startsWith("rate:")) {
                var parts = callbackQuery.getData().split(":");
                try {
                    if (parts.length != 3) throw new IllegalArgumentException();
                    crm.rate(actor, Long.parseLong(parts[1]), Integer.parseInt(parts[2]), null);
                    answerCallback(callbackQuery.getId(), "Спасибо за оценку!", false);
                } catch (IllegalArgumentException ex) {
                    answerCallback(callbackQuery.getId(), "Оценка уже принята или визит недоступен.", true);
                }
                return;
            }
            if (callbackQuery.getData().startsWith("wait:")) {
                String[] parts = callbackQuery.getData().split(":");
                try {
                    if (parts.length != 4) throw new IllegalArgumentException();
                    String answer = waitlist.decide(actor, Long.parseLong(parts[1]), Long.parseLong(parts[2]), parts[3]);
                    answerCallback(callbackQuery.getId(), answer, true);
                } catch (IllegalArgumentException ex) {
                    answerCallback(callbackQuery.getId(), "Проверьте актуальность предложения.", true);
                }
                return;
            }
            var result = rebooking.choose(actor, callbackQuery.getData());
            boolean alert = result.keyboard() == null;
            answerCallback(callbackQuery.getId(), alert ? result.text() : "Выбор принят", alert);
            if (!alert) sender.send(actor, result.text(), result.keyboard());
            return;
        }

        // Проверяем, что кнопку нажал администратор
        if (!adminChatId.equals(callbackQuery.getFrom().getId())) {
            answerCallback(callbackQuery.getId(),
                    "У вас нет прав для управления заявками.", true);
            return;
        }

        String data = callbackQuery.getData();
        String[] parts = data == null ? new String[0] : data.split(":");

        if (parts.length != 3 || !parts[0].equals("booking")) {
            answerCallback(callbackQuery.getId(),
                    "Неизвестное действие.", true);
            return;
        }

        try {
            Long requestId = Long.parseLong(parts[2]);
            String result;

            switch (parts[1]) {
                case "confirm":
                    result = bookingRequestService.confirmRequest(requestId);
                    break;

                case "cancel":
                    result = bookingRequestService.cancelRequest(requestId);
                    break;

                default:
                    result = "Неизвестное действие.";
            }

            answerCallback(callbackQuery.getId(), result, false);

        } catch (NumberFormatException e) {
            answerCallback(callbackQuery.getId(),
                    "Некорректный номер заявки.", true);
        }
    }

    private void answerCallback(String callbackId, String text, boolean showAlert) {
        AnswerCallbackQuery answer = AnswerCallbackQuery.builder()
                .callbackQueryId(callbackId)
                .text(text)
                .showAlert(showAlert)
                .build();

        try {
            telegramClient.execute(answer);
        } catch (TelegramApiException e) {
            // Telegram can expire the callback after the decision has already been committed.
        }
    }
}
