package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;

import java.util.List;

@Service
public class BookingNotificationService {
    private final StudioCatalog catalog;

    private final TelegramMessageSender telegramMessageSender;

    @Value("${telegram.admin-chat-id}")
    private Long adminChatId;

    public BookingNotificationService(TelegramMessageSender telegramMessageSender, StudioCatalog catalog) {
        this.catalog = catalog;
        this.telegramMessageSender = telegramMessageSender;
    }

    public boolean notifyAdmin(BookingRequest request) {

        if (request.isWithdrawn()) {
            return telegramMessageSender.send(adminChatId, "Клиент отменил заявку №" + request.getId()
                    + " · " + request.start().format(BookingRequestService.DATE_TIME)
                    + " · " + request.specialistLabel() + " · " + request.getService());
        }
        String messageText = """
                💅 НОВАЯ ЗАЯВКА НА ЗАПИСЬ

                👤 Клиент: %s
                📞 Телефон: %s

                💅 Услуга: %s
                Мастер: %s · %d мин

                📅 Дата: %s
                🕒 Время: %s

                📌 Статус: Ожидает подтверждения
                🆔 Номер заявки: %d
                """.formatted(
                request.getClientName(),
                request.getPhone(),
                request.getService(),
                request.specialistLabel(), request.duration(),
                request.getDesiredDate().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.uuuu")),
                request.getDesiredTime(),
                request.getId()
        );

        if (request.getOriginalId() != null) {
            messageText = "Перенос визита №" + request.getOriginalId()
                    + ". При подтверждении прежний визит заменится новым.\n" + messageText;
        }
        InlineKeyboardRow row = new InlineKeyboardRow();

        row.add(
                InlineKeyboardButton.builder()
                        .text("✅ Подтвердить")
                        .callbackData("booking:confirm:" + request.getId())
                        .build()
        );

        row.add(
                InlineKeyboardButton.builder()
                        .text("❌ Отклонить")
                        .callbackData("booking:cancel:" + request.getId())
                        .build()
        );

        InlineKeyboardMarkup keyboard = InlineKeyboardMarkup.builder()
                .keyboard(List.of(row))
                .build();

        SendMessage message = SendMessage.builder()
                .chatId(adminChatId.toString())
                .text(messageText)
                .replyMarkup(keyboard)
                .build();

        return telegramMessageSender.send(message);
    }

    public boolean notifyClient(BookingRequest request) {
        if (request.isCancelledByStudio()) {
            return telegramMessageSender.send(request.getUser().getTelegramId(),
                    "Студия отменила визит №" + request.getId() + " на "
                    + request.start().format(BookingRequestService.DATE_TIME) + ". Выберите новое время через /book.");
        }
        String message = request.getStatus() == BookingRequest.BookingStatus.CONFIRMED
                ? """
                  💅 Ваша заявка №%d подтверждена администратором!
                  %s · %s
                  Мастер — %s
                  До встречи в %s!"""
                  .formatted(request.getId(), request.getService(),
                          request.start().format(BookingRequestService.DATE_TIME), request.specialistLabel(), catalog.settings().getTitle())
                : "Заявка №%d отклонена администратором. Нажмите «Записаться», чтобы выбрать другое время."
                  .formatted(request.getId());
        if (request.getOriginalId() != null) {
            message += request.getStatus() == BookingRequest.BookingStatus.CONFIRMED
                    ? "\nВизит №" + request.getOriginalId() + " перенесён."
                    : "\nПрежняя запись №" + request.getOriginalId() + " сохранена.";
        }
        return telegramMessageSender.send(request.getUser().getTelegramId(), message);
    }
}
