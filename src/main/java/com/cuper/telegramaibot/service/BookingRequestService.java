package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

@Service
public class BookingRequestService {

    private final BookingRequestRepository bookingRequestRepository;
    private final BookingNotificationService bookingNotificationService;
    private final TelegramMessageSender telegramMessageSender;

    public BookingRequestService(
            BookingRequestRepository bookingRequestRepository,
            BookingNotificationService bookingNotificationService,
            TelegramMessageSender telegramMessageSender) {
        this.bookingRequestRepository = bookingRequestRepository;
        this.bookingNotificationService = bookingNotificationService;
        this.telegramMessageSender = telegramMessageSender;
    }

    @Transactional
    public BookingRequest createRequest(
            BotUser user,
            String clientName,
            String phone,
            String service,
            LocalDate desiredDate,
            LocalTime desiredTime) {

        BookingRequest request = new BookingRequest(user, clientName, phone, service, desiredDate, desiredTime);

        request.setStatus(BookingRequest.BookingStatus.WAITING_CONFIRMATION);

        BookingRequest savedRequest = bookingRequestRepository.save(request);

        bookingNotificationService.notifyAdmin(savedRequest);

        return savedRequest;
    }

    @Transactional
    public String confirmRequest(Long requestId) {
        return changeRequestStatus(requestId, BookingRequest.BookingStatus.CONFIRMED);
    }

    @Transactional
    public String cancelRequest(Long requestId) {
        return changeRequestStatus(requestId, BookingRequest.BookingStatus.CANCELLED);
    }

    private String changeRequestStatus(Long requestId, BookingRequest.BookingStatus newStatus) {

        BookingRequest request = bookingRequestRepository.findById(requestId).orElse(null);

        if (request == null) {
            return "Заявка №" + requestId + " не найдена.";
        }

        if (request.getStatus() != BookingRequest.BookingStatus.WAITING_CONFIRMATION) {
            return "Заявка №" + requestId + " уже обработана.";
        }

        request.setStatus(newStatus);
        bookingRequestRepository.save(request);

        String clientMessage;

        if (newStatus == BookingRequest.BookingStatus.CONFIRMED) {
            clientMessage = """
                    💅 Ваша заявка №%d подтверждена администратором!

                    Услуга: %s
                    Дата: %s
                    Время: %s

                    Будем рады видеть вас в Luna Nail Studio! 😊
                    """.formatted(
                    request.getId(),
                    request.getService(),
                    request.getDesiredDate(),
                    request.getDesiredTime()
            );
        } else {
            clientMessage = """
                    К сожалению, ваша заявка №%d отклонена администратором.

                    Если хотите выбрать другую дату или время, напишите нам. 😊
                    """.formatted(request.getId());
        }

        telegramMessageSender.send(request.getUser().getTelegramId(), clientMessage);

        return "Заявка №" + requestId + " успешно обработана.";
    }
}
