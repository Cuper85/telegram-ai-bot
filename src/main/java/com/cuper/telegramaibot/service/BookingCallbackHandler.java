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

    @Value("${telegram.admin-chat-id}")
    private Long adminChatId;

    public BookingCallbackHandler(BookingRequestService bookingRequestService, TelegramClient telegramClient) {
        this.bookingRequestService = bookingRequestService;
        this.telegramClient = telegramClient;
    }

    public void handle(CallbackQuery callbackQuery) {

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
