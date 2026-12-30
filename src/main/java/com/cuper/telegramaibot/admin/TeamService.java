package com.cuper.telegramaibot.admin;

import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.*;
import com.cuper.telegramaibot.service.StaffJournal;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.CONFIRMED;
import static com.cuper.telegramaibot.entity.TeamAccount.Role.MASTER;

@Service
@Profile("admin")
public class TeamService {
    private final TeamAccountRepository accounts;
    private final PayRateRepository rates;
    private final StudioExpenseRepository expenses;
    private final SpecialistRepository staff;
    private final StaffEventRepository events;
    private final StaffJournal journal;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public TeamService(TeamAccountRepository accounts, PayRateRepository rates, StudioExpenseRepository expenses,
                       SpecialistRepository staff, StaffEventRepository events, StaffJournal journal,
                       PasswordEncoder encoder, Clock clock) {
        this.accounts = accounts;
        this.rates = rates;
        this.expenses = expenses;
        this.staff = staff;
        this.events = events;
        this.journal = journal;
        this.encoder = encoder;
        this.clock = clock;
    }

    record Identity(String login, String role, String staff) {}
    record AccountView(String login, TeamAccount.Role role, String staff, boolean enabled) {}
    record AccountCommand(String action, String login, String password, TeamAccount.Role role,
                          String staff, long revision) {}
    record RateCommand(String staff, LocalDate effective, Integer fixedRub, Integer percentValue, long revision) {}
    record ExpenseCommand(Long id, LocalDate incurred, Integer amount, StudioExpense.Category category,
                          String memo, long revision) {}
    record Line(long id, String staff, String date, String time, int minutes, String service, String firstName,
                Boolean attended, Integer rating, long net, Integer fixedRub, Integer percentValue, Long payout) {}

    Identity identity() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if ("admin".equals(auth.getName())) return new Identity("admin","OWNER",null);
        var account = accounts.findById(auth.getName()).filter(a -> a.enabled)
                .orElseThrow(() -> new AccessDeniedException("Учётная запись недоступна."));
        return new Identity(account.login, account.role.name(), account.staff);
    }

    void authorizeVisit(BookingRequest row) {
        var viewer = identity();
        if ("MASTER".equals(viewer.role()) && !Objects.equals(viewer.staff(),row.getSpecialist()))
            throw new AccessDeniedException("Запись другого мастера.");
    }

    private void require(boolean valid, String error) {
        if (!valid) throw new IllegalArgumentException(error);
    }

    void account(AccountCommand cmd) {
        String login = Objects.toString(cmd.login(),"").strip().toLowerCase(Locale.ROOT);
        require(login.matches("[a-z][a-z0-9._-]{2,39}") && !login.equals("admin"),"Проверьте логин сотрудника.");
        String action = Objects.toString(cmd.action(),"");
        if (action.equals("create") || action.equals("reset"))
            require(AdminSecurity.validPassword(cmd.password()), "Пароль должен содержать от 14 символов до 72 байт UTF-8.");
        var row = accounts.findById(login).orElse(null);
        if (action.equals("create")) {
            require(row == null && cmd.role() != null, "Проверьте роль и уникальность логина.");
            row = new TeamAccount();
            row.login = login;
            row.role = cmd.role();
            if (row.role == MASTER) {
                require(cmd.staff()!=null && staff.findById(cmd.staff()).filter(Specialist::isActive).isPresent(),
                        "Выберите активного мастера.");
                require(accounts.findByStaff(cmd.staff()).isEmpty(),"У мастера уже есть личный кабинет.");
                row.staff = cmd.staff();
            }
            row.passwordHash = encoder.encode(cmd.password());
            row.enabled = true;
            journal.log("Создание доступа",login + (row.staff == null ? " · Администратор" : " · " + row.staff));
        } else {
            require(row != null,"Сотрудник не найден.");
            switch (action) {
                case "reset" -> {
                    row.passwordHash = encoder.encode(cmd.password());
                    journal.log("Смена пароля",login);
                }
                case "disable" -> {
                    row.enabled = false;
                    journal.log("Отключение доступа",login);
                }
                case "enable" -> {
                    if (row.role == MASTER) require(staff.findById(row.staff).filter(Specialist::isActive).isPresent(),
                            "Сначала активируйте мастера.");
                    row.enabled = true;
                    journal.log("Включение доступа",login);
                }
                default -> throw new IllegalArgumentException("Проверьте действие.");
            }
        }
        row.generation++;
        accounts.save(row);
    }

    void disable(String name) {
        for (var a : accounts.findByStaff(name)) {
            if (a.enabled) {
                a.enabled = false;
                a.generation++;
                journal.log("Отключение доступа",a.login);
            }
        }
    }

    void rate(RateCommand cmd) {
        require(cmd.staff()!=null && staff.existsById(cmd.staff()),"Выберите мастера.");
        require(cmd.effective()!=null && cmd.effective().getYear() >= 1900 && cmd.effective().getYear() <= 9999,
                "Проверьте дату начала.");
        require(cmd.fixedRub()!=null && cmd.percentValue()!=null && cmd.fixedRub()>=0 && cmd.fixedRub()<=10000000 && cmd.percentValue()>=0 && cmd.percentValue()<=100,
                "Проверьте ставку и процент.");
        var row = rates.findByStaffAndEffective(cmd.staff(),cmd.effective()).orElseGet(PayRate::new);
        String old = row.id == null ? "" : row.fixedRub + " ₽ + " + row.percentValue + "% → ";
        row.staff = cmd.staff();
        row.effective = cmd.effective();
        row.fixedRub = cmd.fixedRub();
        row.percentValue = cmd.percentValue();
        rates.save(row);
        journal.log("Ставка мастера",row.staff+" · "+row.effective+" · "+old+row.fixedRub+" ₽ + "+row.percentValue+"%");
    }

    void expense(ExpenseCommand cmd) {
        if (cmd.id()!=null) {
            var row = expenses.findById(cmd.id()).orElseThrow(() -> new IllegalArgumentException("Расход не найден."));
            require(!row.voided,"Расход уже аннулирован.");
            row.voided = true;
            journal.log("Аннулирование расхода","№ "+row.id+" · "+row.amount+" ₽");
            return;
        }
        require(cmd.incurred()!=null && !cmd.incurred().isAfter(LocalDate.now(clock)) && cmd.incurred().getYear()>=1900,
                "Нужна дата понесённого расхода.");
        require(cmd.category()!=null && cmd.amount()!=null && cmd.amount()>0 && cmd.amount()<=100000000,
                "Проверьте категорию и сумму.");
        var row = new StudioExpense();
        row.memo = Objects.toString(cmd.memo(),"").strip();
        require(row.memo.length()<=180 && row.memo.indexOf(0)<0,"Комментарий до 180 символов.");
        row.incurred = cmd.incurred();
        row.category = cmd.category();
        row.amount = cmd.amount();
        expenses.save(row);
        journal.log("Добавление расхода","№ "+row.id+" · "+row.amount+" ₽");
    }

    // Only the surviving billing account of a moved visit participates. Cash flows are
    // assigned to the visit date for this report, not the payment date used by Analytics.
    Map<String,Object> report(Identity viewer, List<BookingRequest> visits, List<Payment> payments) {
        boolean owner = "OWNER".equals(viewer.role());
        if (!owner && viewer.staff()==null) throw new AccessDeniedException("Нет доступа к отчёту.");
        var terms = owner ? rates.findAll() : rates.findByStaff(viewer.staff());
        var history = new HashMap<String,NavigableMap<LocalDate,PayRate>>();
        for (var rate : terms)
            history.computeIfAbsent(rate.staff,k -> new TreeMap<>()).put(rate.effective, rate);
        var net = payments.stream().collect(Collectors.groupingBy(p -> p.account,Collectors.summingLong(p -> p.amount)));
        List<Line> lines = new ArrayList<>();
        for (var v : visits) {
            if (v.getStatus()!=CONFIRMED || (!owner && !viewer.staff().equals(v.getSpecialist()))) continue;
            var table = history.get(v.getSpecialist());
            var entry = table == null ? null : table.floorEntry(v.getDesiredDate());
            var rate = entry == null ? null : entry.getValue();
            boolean done = Boolean.TRUE.equals(v.getAttended());
            long amount = done ? net.getOrDefault(v.account(),0L) : 0;
            Long payout = done && rate!=null ? rate.fixedRub + (amount*rate.percentValue+50)/100 : null;
            String first = v.getClientName().strip().split("\\s+",2)[0];
            // Legacy free-text names may contain a phone number or an email.
            if (!first.matches("[\\p{L}][\\p{L}\\p{M}’'-]{0,59}")) first = "Клиент";
            lines.add(new Line(v.getId(),v.getSpecialist(),v.getDesiredDate().toString(),v.getDesiredTime().toString(),
                    v.duration(),v.getService(),first,v.getAttended(),v.getRating(),amount,
                    rate==null?null:rate.fixedRub,rate==null?null:rate.percentValue,payout));
        }
        var result = new LinkedHashMap<String,Object>();
        result.put("lines",lines);
        result.put("rates",terms);
        if (owner) {
            result.put("accounts",accounts.findAll().stream()
                    .map(a -> new AccountView(a.login,a.role,a.staff,a.enabled)).toList());
            result.put("expenses",expenses.findAll());
            result.put("events",events.findTop200ByOrderByIdDesc());
        }
        return result;
    }
}
