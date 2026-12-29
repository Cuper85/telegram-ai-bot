package com.cuper.telegramaibot.admin;

import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.*;
import com.cuper.telegramaibot.service.BookingRequestService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.CONFIRMED;

@RestController
@Profile("admin")
public class AdminController {
    private final BookingRequestService bookings;
    private final BookingRequestRepository requests;
    private final UserRepository users;
    private final SpecialistRepository specialists;
    private final StudioRepository studios;
    private final OfferingRepository offerings;
    private final Clock clock;
    private final boolean keyConfigured;

    public AdminController(BookingRequestService bookings, BookingRequestRepository requests, UserRepository users,
                           SpecialistRepository specialists, StudioRepository studios, OfferingRepository offerings,
                           Clock clock, @Value("${gemini.key:}") String key) {
        this.bookings = bookings;
        this.requests = requests;
        this.users = users;
        this.specialists = specialists;
        this.studios = studios;
        this.offerings = offerings;
        this.clock = clock;
        this.keyConfigured = !key.isBlank();
    }

    record Settings(String title, boolean assistant, String greeting, String tone, String information, long revision) {}
    record Person(String name, boolean active, List<String> week, boolean create, long revision) {}
    record Service(Long id, String name, int price, int minutes, boolean startingAt, boolean active,
                   List<String> staff, long revision) {}
    record Client(long id, String name, String phone) {}
    record Visit(long id, long clientId, String name, String phone, String service, String staff, String date,
                 String time, int minutes, Integer price, boolean startingAt, String status, Long originalId, Long replacedBy,
                 boolean pendingDelivery) {}
    record Change(String action, Long id, String status, Long clientId, String name, String phone,
                  String service, String staff, String date, String time, Long revision) {}

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @GetMapping("/api/state")
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> state() {
        var s = studios.findById(1L).orElseThrow();
        long rev = s.getRevision();
        var clients = new LinkedHashMap<Long, Client>();
        var visits = new ArrayList<Visit>();
        for (var r : requests.forAdmin()) {
            long user = r.getUser().getId();
            clients.putIfAbsent(user, new Client(user, r.getClientName(), r.getPhone()));
            visits.add(new Visit(r.getId(), user, r.getClientName(), r.getPhone(), r.getService(),
                    r.getSpecialist(), r.getDesiredDate().toString(), r.getDesiredTime().toString(), r.duration(),
                    r.getQuotedPrice(), r.isQuotedStartingAt(), r.getStatus().name(), r.getOriginalId(), r.getReplacedBy(), r.getNotifyAt() != null));
        }
        for (var user : users.findAll()) {
            var name = (Objects.toString(user.getFirstName(), "") + " " + Objects.toString(user.getLastName(), "")).strip();
            clients.putIfAbsent(user.getId(), new Client(user.getId(), name.isEmpty() ? "Клиент №" + user.getId() : name, ""));
        }
        var now = LocalDateTime.now(clock);
        return Map.of("today", now.toLocalDate().toString(), "now", now.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString(),
                "zone", clock.getZone().getId(), "keyConfigured", keyConfigured, "revision", rev,
                "settings", new Settings(s.getTitle(), s.isAssistant(), s.getGreeting(), s.getTone(), s.getInformation(), rev),
                "staff", specialists.findAll().stream().sorted(Comparator.comparing(Specialist::getName))
                        .map(p -> new Person(p.getName(), p.isActive(), p.getWeek(), false, rev)).toList(),
                "services", offerings.findAllByOrderById().stream().map(o -> new Service(o.getId(), o.getName(),
                        o.getPrice(), o.getMinutes(), o.isStartingAt(), o.isActive(), o.getStaff(), rev)).toList(),
                "clients", clients.values(), "visits", visits);
    }

    @PostMapping("/api/visits")
    @Transactional
    public Map<String, Long> visit(@RequestBody Change change) {
        require(change.action() != null, "Укажите действие.");
        if (!change.action().equals("create") && !change.action().equals("move")) {
            require(change.id() != null, "Выберите запись.");
            bookings.manage(change.id(), change.action(), change.status());
            return Map.of("id", change.id());
        }
        var draft = new BookingDraft();
        if (change.action().equals("move")) {
            require(change.id() != null, "Выберите запись.");
            draft.setOriginalId(change.id());
        } else {
            require(change.clientId() != null, "Выберите клиента.");
            draft.setUser(users.findById(change.clientId()).orElseThrow(() -> invalid("Клиент не найден.")));
            draft.setService(field(change.service(), 150));
            draft.setClientName(field(change.name(), 100));
            var phone = field(change.phone(), 30);
            require(phone.matches("\\+?[\\d ()-]+") && phone.replaceAll("\\D", "").matches("\\d{10,15}"),
                    "Проверьте номер телефона.");
            draft.setPhone(phone);
        }
        draft.setSpecialist(field(change.staff(), 100));
        draft.setDesiredDate(LocalDate.parse(field(change.date(), 10)));
        draft.setDesiredTime(LocalTime.parse(field(change.time(), 5)));
        return Map.of("id", bookings.scheduleFromPanel(draft, change.revision()));
    }

    private Studio edit(long revision) {
        var s = studios.findLockedById(1L).orElseThrow();
        require(s.getRevision() == revision, "Настройки уже изменились. Обновите страницу.");
        s.changed();
        return s;
    }

    @PostMapping("/api/staff")
    @Transactional
    public void staff(@RequestBody Person p) {
        edit(p.revision());
        String name = label(p.name(), 60);
        require(!Set.of("сегодня", "завтра", "назад", "отменить", "записаться", "услуги и цены", "мои заявки")
                .contains(name.toLowerCase(Locale.ROOT)), "Имя совпадает с командой бота.");
        require(p.week() != null && p.week().size() == 7, "Укажите график на семь дней.");
        for (var shift : p.week()) {
            if ("-".equals(shift)) continue;
            require(shift != null && shift.matches("\\d\\d:\\d\\d-\\d\\d:\\d\\d"), "Проверьте формат смены.");
            var from = LocalTime.parse(shift.substring(0, 5));
            var to = LocalTime.parse(shift.substring(6));
            require(from.isBefore(to) && from.getHour() >= 10 && !to.isAfter(LocalTime.of(21, 0)),
                    "Смена должна быть в пределах 10:00–21:00.");
        }
        require(!p.active() || p.week().stream().anyMatch(v -> !v.equals("-")), "Добавьте хотя бы одну смену.");
        Specialist person;
        if (p.create()) {
            require(specialists.findAll().stream().noneMatch(a -> name.equalsIgnoreCase(a.getName())),
                    "Мастер с таким именем уже есть.");
            person = new Specialist(name);
        } else {
            person = specialists.findByNameInOrderByName(List.of(name)).stream().findFirst()
                    .orElseThrow(() -> invalid("Мастер не найден."));
        }
        person.configure(p.active(), p.week());
        var now = LocalDateTime.now(clock);
        for (var r : requests.findBySpecialistAndStatusAndDesiredDateGreaterThanEqual(name, CONFIRMED, now.toLocalDate())) {
            if (r.start().plusMinutes(r.duration()).isAfter(now))
                require(person.works(r.start(), r.duration()), "Сначала перенесите запись №" + r.getId() + " за пределами смены.");
        }
        specialists.save(person);
    }

    @PostMapping("/api/services")
    @Transactional
    public void service(@RequestBody Service item) {
        edit(item.revision());
        require(item.price() > 0 && item.price() <= 10000000, "Укажите цену от 1 до 10 000 000 ₽.");
        require(item.minutes() >= 5 && item.minutes() <= 660, "Длительность от 5 до 660 минут.");
        var names = item.staff();
        require(names != null && !names.contains(null) && names.size() <= 60 && (!item.active() || !names.isEmpty())
                && specialists.findAllById(names).size() == names.size(), "Проверьте список мастеров.");
        var all = offerings.findAllByOrderById();
        Offering row;
        if (item.id() == null) {
            String name = label(item.name(), 100);
            require(all.stream().noneMatch(o -> o.getName().equalsIgnoreCase(name)), "Услуга с таким названием уже есть.");
            row = new Offering(all.isEmpty() ? 1L : all.getLast().getId() + 1, name);
        } else {
            row = offerings.findById(item.id()).orElseThrow(() -> invalid("Услуга не найдена."));
        }
        row.configure(item.price(), item.minutes(), item.startingAt(), item.active(), names);
        offerings.save(row);
    }

    @PostMapping("/api/settings")
    @Transactional
    public void settings(@RequestBody Settings data) {
        var s = edit(data.revision());
        s.configure(field(data.title(), 70), data.assistant(), field(data.greeting(), 500),
                field(data.tone(), 80), field(data.information(), 2000));
    }

    private String label(String value, int max) {
        String name = field(value, max);
        require(name.matches("[\\p{L}][\\p{L}\\p{N} .+()/«»&–—-]*")
                && !SalonCatalog.ANYONE.equalsIgnoreCase(name), "Начните название с буквы, проверьте символы.");
        return name;
    }

    private String field(String value, int max) {
        require(value != null && !value.isBlank() && value.length() <= max && value.indexOf(0) < 0,
                "Проверьте заполнение и длину полей.");
        return value.strip();
    }

    private void require(boolean condition, String message) {
        if (!condition) throw invalid(message);
    }
    private IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> error(IllegalArgumentException ex) { return Map.of("error", ex.getMessage()); }

    @ExceptionHandler(DateTimeParseException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> dateError() { return Map.of("error", "Проверьте дату и время."); }
}
