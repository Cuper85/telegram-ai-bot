package com.cuper.telegramaibot.admin;

import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.*;
import com.cuper.telegramaibot.service.*;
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
    private final TeamService team;
    private final StaffJournal journal;
    private final CrmService crm;
    private final CrmDeliveryRepository deliveries;
    private final WorkCalendar work;
    private final ScheduleRuleRepository rules;
    private final PaymentRepository payments;
    private final WaitEntryRepository queue;
    private final WaitlistService waitlist;
    private final boolean keyConfigured;

    public AdminController(BookingRequestService bookings, BookingRequestRepository requests, UserRepository users,
                           SpecialistRepository specialists, StudioRepository studios, OfferingRepository offerings,
                           WorkCalendar work, ScheduleRuleRepository rules, PaymentRepository payments,
                           WaitEntryRepository queue, WaitlistService waitlist, CrmService crm, CrmDeliveryRepository deliveries,
                           Clock clock, TeamService team, StaffJournal journal, @Value("${gemini.key:}") String key) {
        this.crm = crm;
        this.team = team;
        this.journal = journal;
        this.deliveries = deliveries;
        this.bookings = bookings;
        this.requests = requests;
        this.users = users;
        this.specialists = specialists;
        this.studios = studios;
        this.offerings = offerings;
        this.work = work;
        this.rules = rules;
        this.payments = payments;
        this.queue = queue;
        this.waitlist = waitlist;
        this.clock = clock;
        this.keyConfigured = !key.isBlank();
    }

    record Settings(String title, boolean assistant, String greeting, String tone, String information, long revision) {}
    record Person(String name, boolean active, List<String> week, boolean create, long revision) {}
    record Service(Long id, String name, int price, int minutes, boolean startingAt, boolean active,
                   List<String> staff, long revision) {}
    record Client(long id, String name, String phone, boolean telegram, String notes, String preferences,
                  String birthday, boolean consent, long crmVersion, Instant consentAt) {}
    record Visit(long id, long clientId, String name, String phone, String service, String staff, String date,
                 String time, int minutes, Integer price, boolean startingAt, String status, Long originalId, Long replacedBy,
                 boolean pendingDelivery, long account, int discount, Integer finalPrice, Boolean attended,
                 int rewardRate, int redeemed, Integer rating, String feedback) {}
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
        var viewer = team.identity();
        if ("MASTER".equals(viewer.role())) {
            var now = LocalDateTime.now(clock);
            var p = specialists.findById(viewer.staff()).orElseThrow();
            var own = requests.findBySpecialistAndStatus(viewer.staff(), CONFIRMED);
            var amounts = own.isEmpty() ? List.<Payment>of() :
                    payments.findByAccountIn(own.stream().map(BookingRequest::account).toList());
            return Map.of("me",viewer, "settings",Map.of("title",s.getTitle()), "zone",clock.getZone().getId(),
                    "today",now.toLocalDate().toString(), "now",now.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString(),
                    "staff",List.of(new Person(p.getName(),p.isActive(),p.getWeek(),false,rev)),
                    "rules",rules.findByStaff(p.getName()), "business",team.report(viewer,own,amounts));
        }
        var records = requests.forAdmin();
        var receipts = payments.findAll(org.springframework.data.domain.Sort.by("id"));
        var clients = new LinkedHashMap<Long, Client>();
        var visits = new ArrayList<Visit>();
        for (var r : records) {
            long user = r.getUser().getId();
            clients.putIfAbsent(user, client(r.getUser(), r.getClientName(), r.getPhone()));
            visits.add(new Visit(r.getId(), user, r.getClientName(), r.getPhone(), r.getService(),
                    r.getSpecialist(), r.getDesiredDate().toString(), r.getDesiredTime().toString(), r.duration(),
                    r.getQuotedPrice(), r.isQuotedStartingAt(), r.getStatus().name(), r.getOriginalId(), r.getReplacedBy(), r.getNotifyAt() != null,
                    r.account(), r.discount(), r.price(), r.getAttended(), r.rewardRate(), r.redeemed(),
                    r.getRating(), r.getFeedback()));
        }
        for (var user : users.findAll()) {
            var name = (Objects.toString(user.getFirstName(), "") + " " + Objects.toString(user.getLastName(), "")).strip();
            clients.putIfAbsent(user.getId(), client(user, name.isEmpty() ? "Клиент №" + user.getId() : name, ""));
        }
        var now = LocalDateTime.now(clock);
        Map<String, Object> result = new LinkedHashMap<>(Map.of("today", now.toLocalDate().toString(), "now", now.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString(),
                "zone", clock.getZone().getId(), "keyConfigured", keyConfigured, "revision", rev,
                "settings", new Settings(s.getTitle(), s.isAssistant(), s.getGreeting(), s.getTone(), s.getInformation(), rev),
                "staff", specialists.findAll().stream().sorted(Comparator.comparing(Specialist::getName))
                        .map(p -> new Person(p.getName(), p.isActive(), p.getWeek(), false, rev)).toList(),
                "services", offerings.findAllByOrderById().stream().map(o -> new Service(o.getId(), o.getName(),
                        o.getPrice(), o.getMinutes(), o.isStartingAt(), o.isActive(), o.getStaff(), rev)).toList(),
                "clients", clients.values(), "visits", visits));
        result.put("crm", new Rules(s.earnPercent(), s.spendPercent(), s.returnDays(), s.inactiveDays(),
                s.birthdays(), s.reviews(), s.invites(), rev));
        result.put("deliveries", deliveries.findTop100ByOrderBySentAtDesc().stream().map(d ->
                new Delivery(d.clientId, d.kind, d.visitId, d.attempts, d.sentAt, d.retryAt)).toList());
        result.put("reminderMinutes", s.getReminderMinutes());
        result.put("rules", rules.findAll());
        result.put("payments", receipts.stream().map(p -> {
            var at = p.recorded.atZone(clock.getZone());
            return new Money(p.id, p.account, p.visitId, at.toLocalDate().toString(),
                    at.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString(), p.amount, p.method);
        }).toList());
        result.put("waitlist", queue.findAll().stream().map(w -> new WaitView(w.id, w.user.getId(), w.name, w.phone,
                w.user.getTelegramId() != null, w.service, w.staff, w.first, w.last, w.start, w.end, w.state,
                w.sourceId, w.offered, w.offeredStaff, w.visitId, w.sendAt != null)).toList());
        result.put("me",viewer);
        if ("OWNER".equals(viewer.role())) {
            result.put("business",team.report(viewer,records,receipts));
        } else {
            result.put("settings", Map.of("title",s.getTitle()));
            result.remove("deliveries");
            result.remove("keyConfigured");
        }
        return result;
    }

    @PostMapping("/api/accounts")
    @Transactional
    public void account(@RequestBody TeamService.AccountCommand command) {
        edit(command.revision());
        team.account(command);
    }

    @PostMapping("/api/rates")
    @Transactional
    public void rate(@RequestBody TeamService.RateCommand command) {
        edit(command.revision());
        team.rate(command);
    }

    @PostMapping("/api/expenses")
    @Transactional
    public void expense(@RequestBody TeamService.ExpenseCommand command) {
        edit(command.revision());
        team.expense(command);
    }

    @PostMapping("/api/visits")
    @Transactional
    public Map<String, Long> visit(@RequestBody Change change) {
        require(change.action() != null, "Укажите действие.");
        if (!change.action().equals("create") && !change.action().equals("move")) {
            require(change.id() != null, "Выберите запись.");
            bookings.manage(change.id(), change.action(), change.status());
            journal.log(switch (change.action()) {
                case "confirm" -> "Подтверждение заявки";
                case "reject" -> "Отклонение заявки";
                default -> "Отмена записи";
            },"№ " + change.id());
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
            draft.setPhone(phone(change.phone()));
        }
        draft.setSpecialist(field(change.staff(), 100));
        draft.setDesiredDate(LocalDate.parse(field(change.date(), 10)));
        draft.setDesiredTime(LocalTime.parse(field(change.time(), 5)));
        long id = bookings.scheduleFromPanel(draft, change.revision());
        if (draft.getOriginalId() == null) journal.log("Новая запись","№ " + id);
        else journal.log("Перенос записи","№ " + draft.getOriginalId() + " → № " + id);
        return Map.of("id", id);
    }

    record Profile(Long id, String name, String phone, String notes, String preferences, long revision,
                   String birthday, Boolean consent, Long crmVersion) {}
    record RuleInput(Long id, String staff, ScheduleRule.Kind kind, LocalDate first, LocalDate last,
                     LocalTime start, LocalTime end, long revision) {}
    record Reminder(int minutes, long revision) {}
    record Charge(long id, long lastPayment, int oldDiscount, Integer oldPrice, int price,
                  int discount, int amount, Payment.Method method, Integer redeemed, Integer oldRedeemed) {}
    record Money(long id, long account, long visitId, String date, String time, int amount, Payment.Method method) {}
    record WaitInput(Long id, String action, Long sourceId, Long clientId, String service, String staff,
                     LocalDate first, LocalDate last, LocalTime start, LocalTime end, boolean consent, long revision) {}
    record WaitView(long id, long clientId, String name, String phone, boolean telegram, String service, String staff,
                    LocalDate first, LocalDate last, LocalTime start, LocalTime end, WaitEntry.State state,
                    Long sourceId, LocalDateTime offered, String offeredStaff, Long visitId, boolean pending) {}

    private Client client(BotUser u, String fallbackName, String fallbackPhone) {
        return new Client(u.getId(), Objects.requireNonNullElse(u.getProfileName(), fallbackName),
                Objects.requireNonNullElse(u.getContactPhone(), fallbackPhone), u.getTelegramId() != null,
                Objects.toString(u.getNotes(), ""), Objects.toString(u.getPreferences(), ""), u.birthday(),
                u.hasConsent(), u.crmVersion(), u.consentAt());
    }

    @PostMapping("/api/clients")
    @Transactional
    public Map<String,Long> profile(@RequestBody Profile input) {
        edit(input.revision());
        var client = input.id() == null ? new BotUser() : users.findLockedById(input.id()).orElseThrow(() -> invalid("Клиент не найден."));
        String name = field(input.name(), 100);
        String phone = Objects.toString(input.phone(), "").strip();
        if (!phone.isEmpty() || client.getTelegramId() == null) phone = phone(phone);
        String notes = Objects.toString(input.notes(), "").strip();
        String preferences = Objects.toString(input.preferences(), "").strip();
        require(notes.length() <= 2000 && preferences.length() <= 1000 && !notes.contains("\0")
                && !preferences.contains("\0"), "Проверьте длину и формат заметок.");
        if (input.consent() != null || input.birthday() != null) {
            require(client.crmVersion() == Objects.requireNonNullElse(input.crmVersion(), 0L),
                    "Настройки клиента изменились. Обновите страницу.");
            String day = input.birthday();
            if (day != null && !day.isBlank()) {
                try { day = MonthDay.parse("--" + day).toString().substring(2); }
                catch (DateTimeException ex) { throw invalid("Проверьте день и месяц рождения."); }
            } else day = null;
            boolean consent = Boolean.TRUE.equals(input.consent());
            require(!consent || client.getTelegramId() != null, "У клиента нет Telegram.");
            client.preferences(day, consent, clock.instant());
        }
        client.profile(name, phone.isEmpty() ? null : phone, notes, preferences);
        long id = users.save(client).getId();
        journal.log(input.id()==null ? "Добавление клиента" : "Карточка клиента","№ " + id);
        return Map.of("id", id);
    }

    private String phone(String value) {
        var phone = field(value, 30);
        require(phone.matches("\\+?[\\d ()-]+") && phone.replaceAll("\\D", "").matches("\\d{7,15}"),
                "Проверьте номер телефона.");
        return phone;
    }

    private void interval(LocalTime start, LocalTime end) {
        require(start != null && end != null && start.isBefore(end) && start.getHour() >= 10
                && !end.isAfter(LocalTime.of(21,0)) && start.equals(start.truncatedTo(ChronoUnit.MINUTES))
                && end.equals(end.truncatedTo(ChronoUnit.MINUTES)), "Проверьте интервал в пределах 10:00–21:00.");
    }

    @PostMapping("/api/rules")
    @Transactional
    public void scheduleRule(@RequestBody RuleInput data) {
        edit(data.revision());
        var rule = data.id() == null ? new ScheduleRule() : rules.findById(data.id())
                .orElseThrow(() -> invalid("Изменение графика уже удалено."));
        String name = data.id() == null ? field(data.staff(), 60) : rule.staff;
        var person = specialists.findByNameInOrderByName(List.of(name)).stream().findFirst()
                .orElseThrow(() -> invalid("Мастер не найден."));
        if (data.id() != null) {
            rules.delete(rule);
        } else {
            require(data.first() != null && data.last() != null && !data.last().isBefore(data.first()) && data.kind() != null,
                    "Укажите корректные даты и тип изменения.");
            rule.staff = name;
            rule.first = data.first();
            rule.last = data.last();
            rule.kind = data.kind();
            if (!rule.absence()) {
                interval(data.start(), data.end());
                rule.start = data.start();
                rule.end = data.end();
            }
            require(rules.findByStaff(name).stream().noneMatch(other -> !rule.first.isAfter(other.last)
                    && !rule.last.isBefore(other.first) && (rule.kind == ScheduleRule.Kind.SHIFT && other.kind == rule.kind
                    || rule.absence() && other.absence())), "Период пересекается с другой сменой или отсутствием.");
            rules.save(rule);
        }
        work.checkVisits(person);
        journal.log(data.id()==null ? "Изменение графика" : "Удаление исключения",name + " · " + rule.first);
    }

    record Rules(int earn, int spend, int after, int inactive, boolean birthday, boolean review, boolean invite, long revision) {}
    record Delivery(long clientId, CrmDelivery.Kind kind, Long visitId, int attempts, Instant sentAt, Instant retryAt) {}
    record Attendance(long id, Boolean attended) {}
    record Review(long id, int score, String comment) {}

    @PostMapping("/api/crm")
    @Transactional
    public void crm(@RequestBody Rules input) {
        var settings = edit(input.revision());
        require(input.earn() >= 0 && input.earn() <= 100 && input.spend() >= 0 && input.spend() <= 100,
                "Проценты должны быть от 0 до 100.");
        require(input.after() >= 1 && input.after() <= 730 && input.inactive() >= 1 && input.inactive() <= 730,
                "Интервал должен быть от 1 до 730 дней.");
        journal.log("Настройки CRM","Бонусы и сообщения");
        settings.crm(input.earn(), input.spend(), input.after(), input.inactive(),
                input.birthday(), input.review(), input.invite());
    }

    @PostMapping("/api/attendance")
    @Transactional
    public void attendance(@RequestBody Attendance input) {
        var row = requests.findLockedById(input.id()).orElseThrow(() -> invalid("Визит не найден."));
        team.authorizeVisit(row);
        require(input.attended()!=null, "Укажите результат визита.");
        crm.finish(input.id(), input.attended());
        journal.log(input.attended() ? "Визит состоялся" : "Неявка","№ " + input.id());
    }

    @PostMapping("/api/reviews")
    @Transactional
    public void review(@RequestBody Review input) {
        crm.rate(null, input.id(), input.score(), input.comment());
        journal.log("Отзыв со слов клиента","№ " + input.id());
    }

    @PostMapping("/api/reminders")
    @Transactional
    public void reminder(@RequestBody Reminder input) {
        var studio = edit(input.revision());
        require(input.minutes() >= 0 && input.minutes() <= 10080, "От 0 до 10 080 минут.");
        studio.setReminderMinutes(input.minutes());
        journal.log("Настройка напоминаний",input.minutes()+" мин");
        var now = LocalDateTime.now(clock);
        for (var visit : requests.findByStatusAndDesiredDateGreaterThanEqual(CONFIRMED, now.toLocalDate())) {
            if (visit.start().isAfter(now) && !visit.wasReminded()) visit.planReminder(input.minutes(), clock);
        }
    }

    @PostMapping("/api/payments")
    @Transactional
    public void payment(@RequestBody Charge c) {
        var row = requests.findLockedById(c.id()).orElseThrow(() -> invalid("Визит не найден."));
        var history = payments.findByAccountOrderById(row.account());
        require((history.isEmpty() ? 0 : history.getLast().id) == c.lastPayment()
                && row.redeemed() == Objects.requireNonNullElse(c.oldRedeemed(), 0)
                && row.discount() == c.oldDiscount() && Objects.equals(row.price(), c.oldPrice()),
                "Данные об оплате изменились. Обновите страницу.");
        require(row.getReplacedBy() == null && (row.getStatus() == CONFIRMED
                || row.getStatus() == BookingRequest.BookingStatus.CANCELLED && c.amount() < 0),
                "Оплата доступна для подтверждённого визита. После отмены можно оформить возврат.");
        require(c.price() > 0 && c.price() <= 10000000 && c.discount() >= 0 && c.discount() <= c.price(),
                "Скидка должна быть в пределах стоимости услуги.");
        require(row.getQuotedPrice() == null || (row.isQuotedStartingAt() ? c.price() >= row.getQuotedPrice()
                : c.price() == row.getQuotedPrice()), "Проверьте исходную цену услуги.");
        int points = Objects.requireNonNullElse(c.redeemed(), 0);
        if (row.getStatus() != CONFIRMED)
            require(points == row.redeemed() && c.discount() == row.discount() && Objects.equals(c.price(), row.price()),
                    "При возврате нельзя менять условия отменённого визита.");
        crm.validateRedemption(row, points, c.price() - c.discount());
        long paid = history.stream().mapToLong(p -> p.amount).sum();
        require(paid + c.amount() >= 0 && paid + c.amount() <= c.price() - c.discount() - points,
                "Проверьте сумму оплаты, скидку и остаток.");
        row.setTerms(c.price(), c.discount());
        journal.log(c.amount()==0 ? "Условия расчёта" : c.amount()>0 ? "Оплата" : "Возврат",
                "№ " + row.getId() + " · " + c.amount() + " ₽");
        if (c.amount() == 0) return;
        require(c.method() != null, "Выберите способ оплаты.");
        var payment = new Payment();
        payment.account = row.account();
        payment.visitId = row.getId();
        payment.method = c.method();
        payment.recorded = clock.instant();
        payment.amount = c.amount();
        payments.save(payment);
    }

    @PostMapping("/api/waitlist")
    @Transactional
    public Map<String,String> waitlist(@RequestBody WaitInput input) {
        if (input.id() != null) {
            String result = waitlist.decide(null, input.id(), input.sourceId(), input.action());
            journal.log(switch(input.action()) {
                case "take" -> "Ответ на предложение";
                case "stop" -> "Выход из листа ожидания";
                default -> "Пропуск предложения";
            }, "№ " + input.id() + " · " + result);
            return Map.of("message", result);
        }
        edit(input.revision());
        require(input.clientId() != null && input.consent(), "Требуется согласие клиента.");
        var user = users.findById(input.clientId()).orElseThrow(() -> invalid("Клиент не найден."));
        var last = requests.findByUserOrderByIdDesc(user, org.springframework.data.domain.PageRequest.of(0,1));
        var client = client(user, last.isEmpty() ? Objects.toString(user.getFirstName(),"Клиент") : last.getFirst().getClientName(),
                last.isEmpty() ? "" : last.getFirst().getPhone());
        var w = new WaitEntry();
        w.user = user;
        w.name = field(client.name(), 100);
        w.phone = phone(client.phone());
        var item = offerings.findByName(field(input.service(), 100)).filter(Offering::isActive)
                .orElseThrow(() -> invalid("Услуга не найдена."));
        w.service = item.getName();
        w.staff = input.staff() == null || input.staff().isBlank() ? null : input.staff();
        require(specialists.findAllById(item.getStaff()).stream().anyMatch(p -> p.isActive()
                && (w.staff == null || w.staff.equals(p.getName()))), "Выберите доступного специалиста.");
        require(input.first() != null && input.last() != null && !input.first().isBefore(LocalDate.now(clock))
                && !input.last().isBefore(input.first()), "Проверьте даты ожидания.");
        interval(input.start(), input.end());
        require(Duration.between(input.start(), input.end()).toMinutes() >= item.getMinutes(), "Процедура не помещается в интервал.");
        w.first = input.first();
        w.last = input.last();
        w.start = input.start();
        w.end = input.end();
        queue.save(w);
        journal.log("Добавление в лист ожидания","№ " + w.id);
        return Map.of("message","Клиент добавлен в лист ожидания");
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
        work.checkVisits(person);
        specialists.save(person);
        if (!person.isActive()) team.disable(name);
        journal.log(p.create() ? "Добавление мастера" : "Настройки мастера",name);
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
        journal.log("Услуги и цены",row.getName());
    }

    @PostMapping("/api/settings")
    @Transactional
    public void settings(@RequestBody Settings data) {
        var s = edit(data.revision());
        journal.log("Настройки студии","Профиль и ИИ");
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
