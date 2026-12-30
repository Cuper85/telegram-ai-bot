package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Comparator;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.*;

@Service
public class BookingRequestService {
    private final StaffJournal journal;
    private final StudioCatalog catalog;
    public record NotificationDue(Long id) {}
    public record Submission(Long id, String error) {}
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.uuuu в HH:mm");

    private final BookingRequestRepository requests;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final AppointmentSchedule schedule;

    public BookingRequestService(BookingRequestRepository requests, ApplicationEventPublisher events,
                                 Clock clock, AppointmentSchedule schedule, StudioCatalog catalog, StaffJournal journal) {
        this.journal = journal;
        this.catalog = catalog;
        this.requests = requests;
        this.events = events;
        this.clock = clock;
        this.schedule = schedule;
    }

    public record Released(Long visitId) {}

    private void release(BookingRequest visit) {
        if (visit.getSpecialist() != null && upcoming(visit)) events.publishEvent(new Released(visit.getId()));
    }

    private void enqueue(BookingRequest request) {
        if (request.getUser().getTelegramId() == null) return;
        request.queueNotification(clock.instant());
        events.publishEvent(new NotificationDue(request.getId()));
    }

    public boolean upcoming(BookingRequest row) {
        return row.start().isAfter(LocalDateTime.now(clock));
    }

    public static boolean belongsTo(BookingRequest row, BotUser user) {
        return row != null && row.getUser().getId().equals(user.getId());
    }

    @Transactional
    public Submission createRequest(BookingDraft draft) {
        return submit(draft, true);
    }

    private Submission submit(BookingDraft draft, boolean notifyAdmin) {
        BookingRequest old = null;
        if (draft.getOriginalId() != null) {
            old = requests.findLockedById(draft.getOriginalId()).orElse(null);
            if (!belongsTo(old, draft.getUser()) || old.getStatus() != CONFIRMED || !upcoming(old)) {
                return new Submission(null, "Перенос недоступен. Проверьте «Мои заявки».");
            }
            if (old.start().equals(draft.getDesiredDate().atTime(draft.getDesiredTime()))
                    && (draft.getSpecialist() == null || draft.getSpecialist().equals(old.getSpecialist()))) {
                return new Submission(null, "Дата, время и мастер не изменились. Прежняя запись сохранена.");
            }
            if (requests.findByOriginalIdAndStatus(old.getId(), WAITING_CONFIRMATION).isPresent()) {
                return new Submission(null, "Запрос на перенос уже рассматривается.");
            }
        }
        var request = new BookingRequest(draft.getUser(), draft.getClientName(), draft.getPhone(),
                draft.getService(), draft.getDesiredDate(), draft.getDesiredTime());
        var item = catalog.bookable().stream().filter(o -> o.getName().equals(draft.getService())).findFirst();
        if (item.isEmpty()) return new Submission(null, "Услуга больше недоступна. Начните запись заново.");
        if (old == null) request.quote(item.get());
        else request.preserveQuote(old);
        request.setSpecialist(draft.getSpecialist());
        request.setOriginalId(draft.getOriginalId());
        request.setStatus(WAITING_CONFIRMATION);
        requests.save(request);
        if (notifyAdmin) enqueue(request);
        return new Submission(request.getId(), null);
    }

    @Transactional
    public void manage(Long id, String action, String expectedStatus) {
        lockOriginal(id);
        var row = requests.findLockedById(id).orElseThrow(() -> new IllegalArgumentException("Запись не найдена."));
        if (!row.getStatus().name().equals(expectedStatus)) {
            throw new IllegalArgumentException("Статус изменился. Обновите расписание.");
        }
        if (action.equals("confirm") || action.equals("reject")) {
            if (row.getStatus() != WAITING_CONFIRMATION) throw new IllegalArgumentException("Заявка уже обработана.");
            var target = action.equals("confirm") ? CONFIRMED : CANCELLED;
            var result = decide(id, target);
            if (row.getStatus() != target) throw new IllegalArgumentException(result);
        } else if (action.equals("cancel") && row.getStatus() == CONFIRMED && upcoming(row)) {
            requireNoPendingMove(id);
            row.cancelByStudio();
            release(row);
            enqueue(row);
        } else throw new IllegalArgumentException("Действие недоступно для этой записи.");
    }

    private void requireNoPendingMove(Long id) {
        if (requests.findByOriginalIdAndStatus(id, WAITING_CONFIRMATION).isPresent()) {
            throw new IllegalArgumentException("Сначала примите решение по запросу клиента на перенос.");
        }
    }

    @Transactional
    public Long scheduleFromPanel(BookingDraft draft, Long revision) {
        if (draft.getOriginalId() != null) {
            var prior = requests.findLockedById(draft.getOriginalId())
                    .orElseThrow(() -> new IllegalArgumentException("Визит не найден."));
            if (prior.getStatus() != CONFIRMED || !upcoming(prior)) {
                throw new IllegalArgumentException("Перенести можно только предстоящий подтверждённый визит.");
            }
            requireNoPendingMove(prior.getId());
            draft.setClientName(prior.getClientName());
            draft.setPhone(prior.getPhone());
            draft.setUser(prior.getUser());
            draft.setService(prior.getService());
        }
        // Lock any original visit before the catalogue, just like a Telegram decision.
        if (revision == null || catalog.lockRevision() != revision)
            throw new IllegalArgumentException("Обновите каталог перед записью.");
        var result = submit(draft, false);
        if (result.error() != null) throw new IllegalArgumentException(result.error());
        // The delivery worker observes only the final committed status.
        manage(result.id(), "confirm", WAITING_CONFIRMATION.name());
        return result.id();
    }

    @Transactional
    public String confirmRequest(Long id) { return telegramDecision(id, CONFIRMED); }

    @Transactional
    public String cancelRequest(Long id) { return telegramDecision(id, CANCELLED); }

    private String telegramDecision(Long id, BookingRequest.BookingStatus target) {
        lockOriginal(id);
        var row = requests.findLockedById(id).orElse(null);
        boolean pending = row != null && row.getStatus() == WAITING_CONFIRMATION;
        var message = decide(id, target);
        if (pending && row.getStatus() == target) journal.telegram(target == CONFIRMED, id);
        return message;
    }

    // The original must always be locked before its replacement, including client withdrawals.
    private BookingRequest lockOriginal(Long id) {
        return requests.originalFor(id).flatMap(requests::findLockedById).orElse(null);
    }

    private String decide(Long id, BookingRequest.BookingStatus status) {
        var original = lockOriginal(id);
        var request = requests.findLockedById(id).orElse(null);
        if (request == null) return "Заявка №" + id + " не найдена.";
        if (request.getStatus() != WAITING_CONFIRMATION) return "Заявка №" + id + " уже обработана.";
        if (status == CONFIRMED) {
            if (!upcoming(request)) return "Время уже прошло. Отклоните заявку и согласуйте новую дату.";
            if (request.getOriginalId() != null && (!belongsTo(original, request.getUser())
                    || original.getStatus() != CONFIRMED || !upcoming(original))) {
                return "Прежний визит уже недоступен для переноса. Отклоните заявку.";
            }
            var assigned = schedule.assign(request);
            if (assigned.isEmpty()) return "У мастера нет свободного времени. Отклоните заявку или уточните расписание.";
            request.setSpecialist(assigned.get());
            if (original != null) {
                request.carryTerms(original);
                original.replaceWith(id);
                release(original);
            }
            request.planReminder(catalog.settings().getReminderMinutes(), clock);
        }
        request.setStatus(status);
        enqueue(request);
        return "Решение по заявке №" + id + " сохранено.";
    }

    @Transactional
    public String withdraw(BotUser user, Long id) {
        lockOriginal(id);
        var row = requests.findLockedById(id).orElse(null);
        if (!canWithdraw(row, user)) return "Заявка недоступна для отмены.";
        if (row.getStatus() == CONFIRMED) {
            release(row);
            requests.findByOriginalIdAndStatus(id, WAITING_CONFIRMATION).ifPresent(change -> {
                change.withdraw(clock.instant());
                events.publishEvent(new NotificationDue(change.getId()));
            });
        }
        row.withdraw(clock.instant());
        events.publishEvent(new NotificationDue(id));
        return "Заявка №" + id + " отменена.";
    }

    public boolean canWithdraw(BookingRequest row, BotUser user) {
        return belongsTo(row, user) && (row.getStatus() == WAITING_CONFIRMATION
                || (row.getStatus() == CONFIRMED && upcoming(row)));
    }

    public String agenda(String command) {
        var format = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);
        LocalDate day;
        try {
            day = switch (command) {
                case "/today", "/schedule" -> LocalDate.now(clock);
                case "/tomorrow" -> LocalDate.now(clock).plusDays(1);
                default -> LocalDate.parse(command.substring("/schedule ".length()).strip(), format);
            };
        } catch (DateTimeParseException ex) {
            return "Укажите существующую дату в формате /schedule ДД.ММ.ГГГГ.";
        }
        var entries = requests.findByDesiredDateAndStatus(day, CONFIRMED);
        if (entries.isEmpty()) return "На " + format.format(day) + " нет подтверждённых визитов.";
        return "Визиты на " + format.format(day) + " · " + clock.getZone() + "\n"
                + entries.stream().sorted(Comparator.comparing(BookingRequest::start))
                .map(r -> r.getDesiredTime() + "–" + r.getDesiredTime().plusMinutes(r.duration())
                        + " · " + r.specialistLabel() + " · №" + r.getId() + " · " + r.getService())
                .collect(Collectors.joining("\n"));
    }

    public String pending() {
        var rows = requests.findTop20ByStatusOrderByIdAsc(WAITING_CONFIRMATION);
        if (rows.isEmpty()) return "Все заявки обработаны.";
        return rows.stream().map(r -> "№" + r.getId() + " · " + r.start().format(DATE_TIME)
                + " · " + r.getService() + " · " + r.specialistLabel()
                + (r.getNotifyAt() != null ? " (уведомление в очереди)" : ""))
                .collect(Collectors.joining("\n"));
    }

    public List<BookingRequest> page(BotUser user, int index) {
        return requests.findByUserOrderByIdDesc(user, PageRequest.of(index, 5));
    }

    public String description(BookingRequest row) {
        String state = switch (row.getStatus()) {
            case CONFIRMED -> "подтверждена";
            case CANCELLED -> row.getReplacedBy() != null ? "перенесена → №" + row.getReplacedBy()
                    : row.isWithdrawn() ? "отменена вами" : row.isCancelledByStudio() ? "отменена студией" : "отклонена";
            default -> "ожидает решения";
        };
        return "№" + row.getId() + " · " + row.getService() + " · " + row.specialistLabel()
                + (row.getOriginalId() == null ? "" : "\nПеренос визита №" + row.getOriginalId())
                + "\n" + row.start().format(DATE_TIME) + " · " + state;
    }
}
