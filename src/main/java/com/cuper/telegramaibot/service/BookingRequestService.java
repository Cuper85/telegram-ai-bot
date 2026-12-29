package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.*;

@Service
public class BookingRequestService {
    public record NotificationDue(Long id) {}

    private final BookingRequestRepository requests;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public BookingRequestService(BookingRequestRepository requests, ApplicationEventPublisher events, Clock clock) {
        this.requests = requests;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public Long createRequest(BookingDraft draft) {
        var request = new BookingRequest(draft.getUser(), draft.getClientName(), draft.getPhone(),
                draft.getService(), draft.getDesiredDate(), draft.getDesiredTime());
        request.setStatus(WAITING_CONFIRMATION);
        request.queueNotification(clock.instant());
        requests.save(request);
        events.publishEvent(new NotificationDue(request.getId()));
        return request.getId();
    }

    @Transactional
    public String confirmRequest(Long id) {
        return decide(id, BookingRequest.BookingStatus.CONFIRMED);
    }

    @Transactional
    public String cancelRequest(Long id) {
        return decide(id, BookingRequest.BookingStatus.CANCELLED);
    }

    private String decide(Long id, BookingRequest.BookingStatus status) {
        var request = requests.findLockedById(id).orElse(null);
        if (request == null) return "Заявка №" + id + " не найдена.";
        if (request.getStatus() != WAITING_CONFIRMATION) return "Заявка №" + id + " уже обработана.";
        if (status == CONFIRMED && !request.getDesiredDate().atTime(request.getDesiredTime())
                .isAfter(LocalDateTime.now(clock))) {
            return "Время уже прошло. Отклоните заявку и согласуйте новую дату.";
        }
        request.setStatus(status);
        request.queueNotification(clock.instant());
        events.publishEvent(new NotificationDue(id));
        return "Решение по заявке №" + id + " сохранено.";
    }

    public String pending() {
        var rows = requests.findTop20ByStatusOrderByIdAsc(WAITING_CONFIRMATION);
        if (rows.isEmpty()) return "Все заявки обработаны.";
        return rows.stream().map(r -> "№" + r.getId() + " · " + r.getDesiredDate() + " "
                + r.getDesiredTime() + " · " + r.getService()
                + (r.getNotifyAt() != null ? " (уведомление в очереди)" : ""))
                .collect(Collectors.joining("\n"));
    }

    public String recent(BotUser user) {
        var rows = requests.findTop5ByUserOrderByIdDesc(user);
        if (rows.isEmpty()) return "У вас пока нет заявок. Нажмите «Записаться».";
        return rows.stream().map(r -> "№" + r.getId() + " · " + r.getService() + "\n"
                + r.getDesiredDate() + " в " + r.getDesiredTime() + " · " + switch (r.getStatus()) {
                    case CONFIRMED -> "подтверждена";
                    case CANCELLED -> "отклонена";
                    default -> "ожидает решения";
                }).collect(Collectors.joining("\n\n"));
    }
}
