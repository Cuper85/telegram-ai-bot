package com.cuper.telegramaibot;

import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.service.AppointmentSchedule;
import com.cuper.telegramaibot.repository.*;
import com.cuper.telegramaibot.service.StudioCatalog;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

import com.cuper.telegramaibot.service.CrmService;
import com.cuper.telegramaibot.service.CrmMessages;
import com.cuper.telegramaibot.service.TelegramMessageSender;
import com.cuper.telegramaibot.entity.BookingRequest;
import java.time.*;
import java.net.*;
import java.net.http.*;
import java.util.*;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.*;
import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles({"test", "admin"})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"luna.password=offline-admin-test"})
class AdminPanelTest extends SalonScenario {
    @Value("${local.server.port}") int port;
    @Autowired StudioCatalog catalog;
    @Autowired AppointmentSchedule schedule;
    @Autowired OfferingRepository offerings;
    @Autowired SpecialistRepository staff;
    @Autowired StudioRepository studios;
    private final JsonMapper json = new JsonMapper();
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    String token;

    HttpResponse<String> call(String path, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (body != null) {
            builder.header("Content-Type", path.equals("/login") ? "application/x-www-form-urlencoded" : "application/json");
            if (token != null) builder.header("X-CSRF-TOKEN", token);
            builder.POST(HttpRequest.BodyPublishers.ofString(body));
        }
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    void post(String path, Object values, int code) throws Exception {
        var response = call("/api/" + path, json.writeValueAsString(values));
        assertEquals(code, response.statusCode(), response.body());
    }

    void login() throws Exception {
        token = json.readTree(call("/csrf", null).body()).get("token").asString();
        assertEquals(302, call("/login", "username=admin&password=offline-admin-test").statusCode());
        token = json.readTree(call("/csrf", null).body()).get("token").asString();
        assertEquals(200, call("/api/state", null).statusCode());
    }

    @Test void ownerSessionAndCsrfRequired() throws Exception {
        assertEquals(401, call("/api/state", null).statusCode());
        assertEquals(302, call("/", null).statusCode());
        login();
        var data = call("/api/state", null).body();
        assertFalse(data.contains("telegramId"));
        assertFalse(data.contains("offline-admin-test"));
        String valid = token;
        token = null;
        post("settings", Map.of(), 403);
        token = valid;
        assertEquals(302, call("/logout", "").statusCode());
        assertEquals(401, call("/api/state", null).statusCode());
    }

    @Test void telegramToWebAndBack() throws Exception {
        login();
        form();
        say("Да");
        var id = mine().getFirst().getId();
        var confirm = Map.of("action", "confirm", "id", id, "status", WAITING_CONFIRMATION);
        post("visits", confirm, 200);
        post("visits", confirm, 409);
        var visit = mine().getFirst();
        assertEquals(CONFIRMED, visit.getStatus());
        assertTrue(sent.getLast().getText().contains("подтверждена"));
        var date = visit.getDesiredDate().toString();
        var name = visit.getSpecialist();
        long rev = catalog.settings().getRevision();
        post("staff", Map.of("create", false, "name", name, "active", false, "week", Collections.nCopies(7, "-"), "revision", rev), 409);
        post("visits", Map.of("action", "move", "id", id, "staff", name, "date", date, "time", "20:30", "revision", rev), 409);
        assertEquals(1, mine().size());
        post("visits", Map.of("action", "move", "id", id, "staff", name, "date", date, "time", "14:30", "revision", rev), 200);
        var next = mine().getFirst();
        assertEquals(next.getId(), mine().getLast().getReplacedBy());
        assertEquals(2200, next.getQuotedPrice());
        assertTrue(sent.getLast().getText().contains("перенесён"));
        post("visits", Map.of("action", "cancel", "id", next.getId(), "status", CONFIRMED), 200);
        assertTrue(mine().getFirst().isCancelledByStudio());
        assertTrue(sent.getLast().getText().contains("отменила"));
    }

    @Test void declineClosesTelegramRequest() throws Exception {
        login();
        form();
        say("Да");
        var id = mine().getFirst().getId();
        post("visits", Map.of("action", "reject", "id", id, "status", WAITING_CONFIRMATION), 200);
        assertEquals(CANCELLED, mine().getFirst().getStatus());
        assertTrue(sent.getLast().getText().contains("отклонена"));
        var choices = (org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup)
                sent.getLast().getReplyMarkup();
        var labels = choices.getKeyboard().stream().flatMap(Collection::stream).map(b -> b.getText()).toList();
        assertTrue(labels.contains("17:00"));
        assertFalse(labels.contains("15:00"));
        post("visits", Map.of("action", "confirm", "id", id, "status", WAITING_CONFIRMATION), 409);
    }

    @Test void invalidEditsCannotChangeRevision() throws Exception {
        login();
        long rev = catalog.settings().getRevision();
        for (String badShift : List.of("00:00-15:00", "11:00-10:00", "10:00-22:00")) {
            post("staff", Map.of("name", "Тест", "active", true, "create", true, "revision", rev,
                    "week", Collections.nCopies(7, badShift)), 409);
        }
        post("services", Map.of("name", "Тест", "price", 0, "minutes", 60, "active", true,
                "startingAt", false, "revision", rev, "staff", List.of("Анна")), 409);
        assertEquals(rev, catalog.settings().getRevision());
    }

    @Test void sharedScheduleAndSettings() throws Exception {
        login();
        var initial = catalog.settings();
        long rev = initial.getRevision();
        String name = "Мастер " + uid;
        String service = "Пробная услуга " + uid;
        try {
            post("staff", Map.of("create", true, "name", name, "active", true, "revision", rev,
                    "week", Collections.nCopies(7, "11:00-15:00")), 200);
            post("services", Map.of("revision", rev, "price", 500, "active", true, "startingAt", false, "minutes", 45), 409);
            post("services", Map.of("name", service, "price", 1500, "minutes", 45, "staff", List.of(name),
                    "active", true, "startingAt", false, "revision", ++rev), 200);
            assertTrue(catalog.menu().contains(service));
            assertEquals(List.of(name), catalog.qualified(service));
            post("settings", Map.of("title", "Тест", "assistant", false, "tone", "Кратко", "information", "Москва",
                    "greeting", "Добрый день!", "revision", ++rev), 200);
            say("/start");
            assertEquals("Добрый день!", sent.getLast().getText());
            var visit = new HashMap<String, Object>(Map.of("action", "create", "clientId", user().getId(),
                    "name", "Тест", "phone", PHONE, "staff", name, "service", service, "revision", ++rev,
                    "date", java.time.LocalDate.now().plusDays(4).toString(), "time", "14:30"));
            post("visits", visit, 409);
            visit.put("time", "14:15");
            post("visits", visit, 200);
            post("visits", visit, 409);
            var item = offerings.findByName(service).orElseThrow();
            post("services", Map.of("id", item.getId(), "price", 2500, "minutes", 30, "staff", List.of(name),
                    "active", true, "startingAt", false, "revision", rev), 200);
            assertEquals(45, mine().getFirst().duration());
            assertEquals(1500, mine().getFirst().getQuotedPrice());
            assertEquals(30, catalog.duration(service));
            var previous = mine().getFirst();
            var move = new BookingDraft();
            move.setOriginalId(previous.getId());
            move.setSpecialist(name);
            move.setService(service);
            move.setDesiredDate(previous.getDesiredDate());
            assertEquals(45, schedule.duration(move));
            assertFalse(schedule.canRequest(move, java.time.LocalTime.of(14, 30)));
            assertFalse(schedule.suggestions(move).contains(java.time.LocalTime.of(14, 30)));
            assertTrue(schedule.canRequest(move, java.time.LocalTime.of(14, 15)));
            post("visits", visit, 409);
            post("visits", Map.of("id", previous.getId(), "action", "move", "staff", name, "revision", rev + 1,
                    "date", previous.getDesiredDate().toString(), "time", "12:00"), 200);
            assertEquals(45, mine().getFirst().duration());
            assertEquals(1500, mine().getFirst().getQuotedPrice());
        } finally {
            studios.save(initial);
            offerings.findByName(service).ifPresent(offerings::delete);
            staff.deleteById(name);
        }
    }
    @Autowired PaymentRepository payments;
    @Autowired WaitEntryRepository queue;
    @Autowired ScheduleRuleRepository rules;
    @Autowired com.cuper.telegramaibot.service.WaitlistService waitlist;

    private String day() {
        return java.time.LocalDate.now(java.time.ZoneId.of("Europe/Moscow")).plusDays(6).toString();
    }
    private long create(long client, String time) throws Exception {
        var body = Map.of("action", "create", "clientId", client, "service", "Маникюр без покрытия",
                "name", "Вера", "phone", PHONE, "staff", "Анна", "date", day(), "time", time,
                "revision", catalog.settings().getRevision());
        var r = call("/api/visits", json.writeValueAsString(body));
        assertEquals(200, r.statusCode(), r.body());
        return json.readTree(r.body()).get("id").asLong();
    }

    @Test void manualClientNotesDiscountPaymentRefundAndMove() throws Exception {
        login();
        var response = call("/api/clients",json.writeValueAsString(Map.of("name","Вера","phone",PHONE,
                "notes","Позвонить", "preferences","После обеда","revision",catalog.settings().getRevision())));
        assertEquals(200,response.statusCode(),response.body());
        var client = users.findById(json.readTree(response.body()).get("id").asLong()).orElseThrow();
        assertNull(client.getTelegramId());
        assertEquals("Позвонить",client.getNotes());
        assertTrue(call("/api/state",null).body().contains("После обеда"));
        long id = create(client.getId(), "14:00");
        try {
            var row = requests.findById(id).orElseThrow();
            assertNull(row.getNotifyAt());
            assertNull(row.getRemindAt());
            var charge = new HashMap<String,Object>(Map.of("id",id,"oldPrice",1200,"oldDiscount",0,
                    "discount",200,"amount",1000,"price",1200,"lastPayment",0,"method","CARD"));
            post("payments",charge,200);
            post("payments",charge,409);
            post("visits", Map.of("id",id,"action","move","staff","Анна","revision",catalog.settings().getRevision(),
                    "date",day(),"time","16:00"),200);
            long moved = requests.findById(id).orElseThrow().getReplacedBy();
            assertEquals(id,requests.findById(moved).orElseThrow().account());
            charge.put("id",moved);
            charge.put("oldDiscount",200);
            charge.put("lastPayment",payments.findByAccountOrderById(id).getFirst().id);
            charge.put("amount",1);
            post("payments",charge,409);
            charge.put("amount",-400);
            post("payments",charge,200);
            assertEquals(600, payments.findByAccountOrderById(id).stream().mapToInt(p->p.amount).sum());
            assertTrue(sent.isEmpty());
        } finally {
            payments.deleteAll(payments.findByAccountOrderById(id));
            requests.deleteAll(requests.findByUserOrderByIdDesc(client, org.springframework.data.domain.Pageable.unpaged()));
            users.delete(client);
        }
    }

    @Test void customShiftBreaksAndAbsencesMatchBotAndPanel() throws Exception {
        login();
        say("/start");
        var d = new BookingDraft();
        d.setUser(user());
        d.setService("Маникюр без покрытия");
        d.setSpecialist("Анна");
        d.setDesiredDate(java.time.LocalDate.parse(day()));
        var initial = catalog.settings();
        long rev = initial.getRevision();
        var body = new HashMap<String,Object>(Map.of("staff","Анна","first",day(),"last",day(),
                "start","11:15","end","18:00","kind","SHIFT","revision",rev));
        try {
            post("rules",body,200);
            assertEquals("11:15",schedule.suggestions(d).getFirst().toString());
            body.put("kind","LUNCH");
            body.put("start","13:00");
            body.put("end","14:15");
            body.put("revision",++rev);
            post("rules",body,200);
            assertFalse(schedule.canRequest(d,java.time.LocalTime.of(12,30)));
            assertTrue(schedule.canRequest(d,java.time.LocalTime.of(12,0)));
            assertTrue(schedule.suggestions(d).contains(java.time.LocalTime.of(14,15)));
            body.put("kind","BUFFER");
            body.put("start","14:00");
            body.put("end","14:30");
            body.put("revision",++rev);
            post("rules",body,200);
            assertFalse(schedule.canRequest(d,java.time.LocalTime.of(14,15)));
            body.put("kind","VACATION");
            body.put("revision",++rev);
            post("rules",body,200);
            assertTrue(schedule.suggestions(d).isEmpty());
            var vacation = rules.findByStaff("Анна").stream().filter(r->r.kind.name().equals("VACATION")).findFirst().orElseThrow();
            post("rules",Map.of("id",vacation.id,"revision",++rev),200);
            create(user().getId(),"15:00");
            body.put("kind","SICK");
            body.put("revision",++rev);
            post("rules",body,409);
        } finally {
            rules.deleteAll(rules.findByStaff("Анна"));
            studios.save(initial);
        }
    }

    @Test void reminderSettingsUpdateFutureVisits() throws Exception {
        login();
        say("/start");
        var initial = catalog.settings();
        try {
            long id = create(user().getId(),"12:00");
            var before = requests.findById(id).orElseThrow().getRemindAt();
            post("reminders",Map.of("revision",initial.getRevision(),"minutes",120),200);
            assertEquals(before.plusSeconds(22*3600),requests.findById(id).orElseThrow().getRemindAt());
            post("reminders",Map.of("revision",initial.getRevision()+1,"minutes",0),200);
            assertNull(requests.findById(id).orElseThrow().getRemindAt());
        } finally { studios.save(initial); }
    }

    @Test void clientCancellationOffersOneVisitToTwoClientsAndOnlyFirstCanBook() throws Exception {
        login();
        say("/start");
        var phone = new com.cuper.telegramaibot.entity.BotUser();
        var chat = new com.cuper.telegramaibot.entity.BotUser(uid + 800000, null, "Алиса", null, "ru", null);
        phone.profile("Вера", PHONE, "", "");
        chat.profile("Алиса", PHONE, "", "");
        var clients = users.saveAll(List.of(phone, chat));
        try {
            long visit = create(user().getId(), "14:00");
            for (var client : clients) {
                post("waitlist", Map.of("clientId", client.getId(), "staff", "Анна", "service", "Маникюр без покрытия",
                        "first", day(), "last", day(), "start", "14:00", "end", "15:00", "consent", true,
                        "revision", catalog.settings().getRevision()), 200);
            }
            say("Отменить №" + visit);
            assertTrue(queue.findByStateOrderById(com.cuper.telegramaibot.entity.WaitEntry.State.OFFERED).isEmpty());
            say("Да, отменить №" + visit);
            var offers = queue.findByStateOrderById(com.cuper.telegramaibot.entity.WaitEntry.State.OFFERED);
            assertEquals(2, offers.size());
            assertNull(offers.getFirst().sendAt);
            assertEquals(1, sent.stream().filter(m -> m.getText().contains("Освободилось")).count());
            post("waitlist", Map.of("id", offers.getFirst().id, "sourceId", visit, "action", "take",
                    "consent", false, "revision", catalog.settings().getRevision()), 200);
            assertTrue(waitlist.decide(chat.getTelegramId(), offers.getLast().id, visit, "take").contains("неактуально"));
            var rows = requests.findByUserOrderByIdDesc(phone, org.springframework.data.domain.Pageable.unpaged());
            assertEquals(1, rows.size());
            assertEquals(CONFIRMED, rows.getFirst().getStatus());
            assertNull(rows.getFirst().getNotifyAt());
            assertTrue(requests.findByUserOrderByIdDesc(chat, org.springframework.data.domain.Pageable.unpaged()).isEmpty());
        } finally {
            for (var client : clients) {
                queue.deleteAll(queue.findAll().stream().filter(w -> w.user.getId().equals(client.getId())).toList());
                requests.deleteAll(requests.findByUserOrderByIdDesc(client, org.springframework.data.domain.Pageable.unpaged()));
            }
            users.deleteAll(clients);
        }
    }

    @Test void cancellationOffersOnlyMatchingClientsAndRechecksOnAcceptance() throws Exception {
        login();
        say("/start");
        var other = users.save(new com.cuper.telegramaibot.entity.BotUser(uid+900000, null,"Елена",null,"ru",null));
        other.profile("Елена", PHONE, "", "");
        users.save(other);
        long visit = create(user().getId(),"14:00");
        var info = new HashMap<String,Object>(Map.of("clientId",other.getId(),"staff","Анна","service","Маникюр без покрытия",
                "first",day(),"last",day(),"start","13:00","end","15:00","consent",false,"revision",catalog.settings().getRevision()));
        try {
            post("waitlist",info,409);
            info.put("consent",true);
            post("waitlist",info,200);
            info.put("start","16:00");
            info.put("end","18:00");
            info.put("revision",catalog.settings().getRevision());
            post("waitlist",info,200);
            post("visits", Map.of("action","cancel","id",visit,"status",CONFIRMED),200);
            var matches = queue.findByStateOrderById(com.cuper.telegramaibot.entity.WaitEntry.State.OFFERED);
            assertEquals(1,matches.size());
            var offer = matches.getFirst();
            assertTrue(sent.stream().anyMatch(m->m.getChatId().equals(other.getTelegramId().toString())
                    && m.getText().contains("Освободилось") && m.getText().contains("14:00")));
            assertThrows(IllegalArgumentException.class,()->waitlist.decide(uid,offer.id,visit,"take"));
            // A regular booking can take the slot before the recipient answers.
            long replacement = create(user().getId(),"14:00");
            waitlist.poll();
            assertTrue(queue.findByStateOrderById(com.cuper.telegramaibot.entity.WaitEntry.State.OFFERED).isEmpty());
            post("visits", Map.of("action","cancel","id",replacement,"status",CONFIRMED),200);
            assertTrue(waitlist.decide(other.getTelegramId(),offer.id,visit,"take").contains("неактуально"));
            assertTrue(waitlist.decide(other.getTelegramId(),offer.id,replacement,"take").contains("подтверждён"));
            assertTrue(waitlist.decide(other.getTelegramId(),offer.id,visit,"take").contains("неактуально"));
            var rows = requests.findByUserOrderByIdDesc(other,org.springframework.data.domain.Pageable.unpaged());
            assertEquals(1,rows.size());
            assertEquals(CONFIRMED,rows.getFirst().getStatus());
        } finally {
            queue.deleteAll(queue.findAll().stream().filter(w->w.user.getId().equals(other.getId())).toList());
            requests.deleteAll(requests.findByUserOrderByIdDesc(other,org.springframework.data.domain.Pageable.unpaged()));
            users.delete(other);
        }
    }

    @Autowired CrmService crm;
    @Autowired CrmDeliveryRepository deliveries;
    @Autowired TelegramMessageSender sender;
    @Autowired org.springframework.transaction.PlatformTransactionManager manager;

    private BookingRequest historical(int days) {
        var v = new BookingRequest(user(), "Тест", PHONE, "Маникюр без покрытия",
                LocalDate.now(ZoneId.of("Europe/Moscow")).minusDays(days), LocalTime.of(11,0));
        v.setStatus(CONFIRMED);
        v.setSpecialist("Анна");
        v.quote(offerings.findByName(v.getService()).orElseThrow());
        return requests.save(v);
    }

    private void charge(long id, int amount, int points, int expected) throws Exception {
        var paid = payments.findByAccountOrderById(id);
        var body = Map.of("id",id, "price",1200, "discount",0, "oldPrice",1200, "oldDiscount",0,
                "lastPayment",paid.isEmpty() ? 0L : paid.getLast().id, "method","CASH", "redeemed",points,
                "oldRedeemed",requests.findById(id).orElseThrow().redeemed(), "amount",amount);
        post("payments",body,expected);
    }

    @Test void pointsAreNetOfRefundsAndRestrictedByAccountAndVisit() throws Exception {
        login();
        say("/start");
        var first = historical(3);
        var second = historical(1);
        try {
            charge(first.getId(), 1200, 0, 200);
            assertEquals(0, crm.balance(user(), null));
            var finish = Map.of("id",first.getId(), "attended",true);
            post("attendance",finish,200);
            post("attendance",finish,409);
            assertEquals(60, crm.balance(user(), null));
            charge(first.getId(), -200, 0, 200);
            assertEquals(50, crm.balance(user(), null));
            charge(first.getId(), 0, 50, 409);
            charge(second.getId(), 0, 51, 409);
            charge(second.getId(), 1150, 50, 200);
            assertEquals(0, crm.balance(user(), null));
            post("attendance",Map.of("id",second.getId(),"attended",false),409);
            post("attendance",Map.of("id",second.getId(),"attended",true),200);
            say("/bonus");
            assertTrue(sent.getLast().getText().contains("57"));
            assertEquals(57, crm.balance(user(), null));
            charge(first.getId(), -1000, 0, 200);
            assertEquals(7, crm.balance(user(), null));
        } finally {
            payments.deleteAll(payments.findByAccountIn(List.of(first.getId(),second.getId())));
        }
    }

    @Test void feedbackBelongsToAnAttendedVisitAndNeverGoesToAi() throws Exception {
        login();
        say("/start");
        long future = create(user().getId(),"14:00");
        post("attendance", Map.of("id",future,"attended",true),409);
        long missed = historical(5).getId();
        post("attendance", Map.of("id",missed,"attended",false),200);
        post("reviews", Map.of("id",missed,"score",4),409);
        long past = historical(2).getId();
        post("attendance", Map.of("id",past,"attended",true),200);
        assertThrows(IllegalArgumentException.class, () -> crm.rate(uid + 1,past,1,""));
        say("/review " + past + " 7");
        assertNull(requests.findById(past).orElseThrow().getRating());
        var cb = new org.telegram.telegrambots.meta.api.objects.CallbackQuery();
        cb.setFrom(new org.telegram.telegrambots.meta.api.objects.User(uid,"Тест",false));
        cb.setMessage(input("",uid).getMessage());
        cb.setId("rating");
        cb.setData("rate:" + past + ":5");
        var update = new org.telegram.telegrambots.meta.api.objects.Update();
        update.setUpdateId(++updateId);
        update.setCallbackQuery(cb);
        bot.consume(update);
        assertEquals(5,requests.findById(past).orElseThrow().getRating());
        say("/review " + past + " 5 Всё отлично!", "/review " + past + " 1 Изменение");
        assertEquals("Всё отлично!",requests.findById(past).orElseThrow().getFeedback());
        assertTrue(call("/api/state",null).body().contains("Всё отлично!"));
        org.mockito.Mockito.verifyNoInteractions(ai);
    }

    private CrmMessages worker(int hour) {
        var zone = ZoneId.of("Europe/Moscow");
        Clock clock = Clock.fixed(LocalDate.now(zone).atTime(hour,0).atZone(zone).toInstant(), zone);
        return new CrmMessages(deliveries, users, requests, catalog, sender, clock, manager);
    }

    @Test void optInQuietHoursBirthdayReviewAndOptOut() throws Exception {
        login();
        say("/start");
        var initial = catalog.settings();
        var id = user().getId();
        long visit = historical(1).getId();
        try {
            post("crm",Map.of("earn",5,"spend",30,"after",28,"inactive",60,"birthday",true,
                    "review",true,"invite",true,"revision",initial.getRevision()),200);
            post("attendance",Map.of("id",visit,"attended",true),200);
            sent.clear();
            worker(12).poll();
            assertTrue(sent.isEmpty());
            var p = new HashMap<String,Object>(Map.of("id",id,"name","Тест","phone",PHONE,
                    "birthday","02-30","consent",true,"crmVersion",0,"revision",initial.getRevision()+1));
            post("clients",p,409);
            p.put("birthday",LocalDate.now(ZoneId.of("Europe/Moscow")).toString().substring(5));
            post("clients",p,200);
            worker(9).poll();
            assertTrue(sent.isEmpty());
            for (int n=0;n<4;n++) worker(12).poll();
            assertEquals(2,sent.size());
            assertTrue(sent.getFirst().getText().contains("рождения"));
            assertTrue(sent.getLast().getText().contains("/review " + visit));
            assertNotNull(sent.getLast().getReplyMarkup());
            say("/stopcrm");
            assertFalse(user().hasConsent());
            p.put("revision",initial.getRevision()+2);
            p.put("crmVersion",1);
            post("clients",p,409);
        } finally {
            deliveries.deleteAll(deliveries.findAll().stream().filter(d -> d.clientId.equals(id)).toList());
            studios.save(initial);
        }
    }

    @Test void inviteWaitsUntilThereIsNoFutureBookingAndOnlyRunsOnce() throws Exception {
        login();
        say("/start");
        var initial = catalog.settings();
        var client = user();
        try {
            long past = historical(64).getId();
            crm.finish(past,true);
            client.preferences(null,true,Instant.now());
            users.save(client);
            post("crm",Map.of("earn",5,"spend",30,"after",28,"inactive",60,"birthday",false,
                    "review",false,"invite",true,"revision",initial.getRevision()),200);
            long next = create(client.getId(),"17:00");
            sent.clear();
            worker(15).poll();
            assertTrue(sent.isEmpty());
            post("visits",Map.of("id",next,"action","cancel","status",CONFIRMED),200);
            sent.clear();
            worker(15).poll();
            worker(15).poll();
            assertEquals(1, sent.size());
            assertTrue(sent.getFirst().getText().contains("/book"));
        } finally {
            say("/stopcrm");
            deliveries.deleteAll(deliveries.findAll().stream().filter(d -> d.clientId.equals(client.getId())).toList());
            studios.save(initial);
        }
    }
    @Autowired TeamAccountRepository employees;
    @Autowired StudioExpenseRepository expenses;
    @Autowired PayRateRepository rates;
    @Autowired StaffEventRepository journal;

    private AdminPanelTest employee(String login, String role) throws Exception {
        post("accounts",Map.of("login",login,"password","offline-employee-123","role",role,
                "staff","Анна","action","create","revision",catalog.settings().getRevision()),200);
        var session = new AdminPanelTest();
        session.port = port;
        session.token = json.readTree(session.call("/csrf",null).body()).get("token").asString();
        assertEquals(302,session.call("/login","username="+login+"&password=offline-employee-123").statusCode());
        session.token = json.readTree(session.call("/csrf",null).body()).get("token").asString();
        assertEquals(200,session.call("/api/state",null).statusCode());
        return session;
    }

    @Test void masterSeesAndCompletesOnlyOwnVisitsAndAccessCanBeRevoked() throws Exception {
        login();
        say("/start");
        var other = historical(3);
        other.setSpecialist("Другой мастер");
        requests.save(other);
        var own = historical(2);
        own.setClientName(PHONE);
        requests.save(own);
        var login = "master"+uid;
        try {
            var master = employee(login,"MASTER");
            var state = json.readTree(master.call("/api/state",null).body());
            assertEquals("MASTER",state.get("me").get("role").asString());
            for (var key : List.of("clients","visits","payments","waitlist","crm","deliveries"))
                assertFalse(state.has(key),key);
            var business = state.get("business");
            assertEquals(1,business.get("lines").size());
            assertEquals(own.getId().longValue(),business.get("lines").get(0).get("id").asLong());
            for (var key : List.of("accounts","expenses","events")) assertFalse(business.has(key));
            assertFalse(state.toString().contains(PHONE));
            for (var path : List.of("clients","payments","visits","rates","expenses","accounts","staff","settings"))
                master.post(path,Map.of(),403);
            master.post("attendance",Map.of("id",other.getId(),"attended",true),403);
            assertNull(requests.findById(other.getId()).orElseThrow().getAttended());
            master.post("attendance",Map.of("id",own.getId()),409);
            master.post("attendance",Map.of("id",own.getId(),"attended",true),200);
            assertTrue(journal.findTop200ByOrderByIdDesc().stream().anyMatch(e ->
                    e.actor.equals(login) && e.operation.equals("Визит состоялся")));
            post("accounts",Map.of("login",login,"action","disable","revision",catalog.settings().getRevision()),200);
            assertEquals(401,master.call("/api/state",null).statusCode());
        } finally { employees.deleteById(login); }
    }

    @Test void managerCanBookButCannotAccessPayrollAndPasswordResetEndsSession() throws Exception {
        login();
        say("/start");
        var name = "desk"+uid;
        try {
            var desk = employee(name,"MANAGER");
            var state = json.readTree(desk.call("/api/state",null).body());
            assertFalse(state.has("business"));
            assertFalse(state.has("deliveries"));
            assertTrue(state.has("clients"));
            for (var path : List.of("rates","expenses","accounts","crm","rules","services","settings","staff","reminders"))
                desk.post(path,Map.of(),403);
            desk.post("visits",Map.of("action","create","clientId",user().getId(),"service","Маникюр без покрытия",
                    "name","Тест","phone",PHONE,"staff","Анна","date",day(),"time","12:00",
                    "revision",catalog.settings().getRevision()),200);
            assertTrue(journal.findTop200ByOrderByIdDesc().stream().anyMatch(e -> e.actor.equals(name)));
            var ownerState = call("/api/state",null).body();
            assertFalse(ownerState.contains("offline-employee-123"));
            assertFalse(ownerState.contains("passwordHash"));
            post("accounts",Map.of("login",name,"action","reset","password","offline-replacement-test",
                    "revision",catalog.settings().getRevision()),200);
            assertEquals(401,desk.call("/api/state",null).statusCode());
        } finally { employees.deleteById(name); }
    }

    @Test void effectiveRatesApplyToAttendedNetPaymentsAndRefundsOnly() throws Exception {
        login();
        say("/start");
        var past = historical(4);
        var missed = historical(2);
        try {
            crm.finish(past.getId(),true);
            crm.finish(missed.getId(),false);
            charge(past.getId(),1101,0,200);
            post("rates",Map.of("staff","Анна","effective",past.getDesiredDate().toString(),"fixedRub",100,
                    "percentValue",50,"revision",catalog.settings().getRevision()),200);
            post("rates",Map.of("staff","Анна","effective",missed.getDesiredDate().toString(),"fixedRub",900,
                    "percentValue",10,"revision",catalog.settings().getRevision()),200);
            var lines = json.readTree(call("/api/state",null).body()).get("business").get("lines");
            for (var item : lines) {
                if (item.get("id").asLong()==past.getId()) assertEquals(651,item.get("payout").asLong());
                if (item.get("id").asLong()==missed.getId()) assertTrue(item.get("payout").isNull());
            }
            charge(past.getId(),-301,0,200);
            var actual = json.readTree(call("/api/state",null).body()).get("business").get("lines");
            assertTrue(actual.values().stream().anyMatch(v -> v.get("id").asLong()==past.getId() && v.get("payout").asLong()==500));
        } finally {
            payments.deleteAll(payments.findByAccountOrderById(past.getId()));
            rates.deleteAll(rates.findByStaff("Анна"));
        }
    }

    @Test void voidsAreRetainedAndRejectedOperationsDoNotCreateEvents() throws Exception {
        login();
        long before = journal.count();
        long revision = catalog.settings().getRevision();
        post("accounts",Map.of("login","admin","role","MANAGER","action","create",
                "password","offline-employee-123","revision",revision),409);
        post("rates",Map.of("staff","Анна","effective",day(),"fixedRub",0,"percentValue",101,"revision",revision),409);
        post("rates",Map.of("staff","Анна","effective",day(),"percentValue",50,"revision",revision),409);
        var payload = new HashMap<String,Object>(Map.of("incurred",day(),"amount",120,"category","RENT","revision",revision));
        post("expenses",payload,409);
        assertEquals(before,journal.count());
        payload.put("incurred",LocalDate.now(ZoneId.of("Europe/Moscow")).toString());
        post("expenses",payload,200);
        post("expenses",payload,409);
        var expense = expenses.findAll().getLast();
        try {
            post("expenses",Map.of("id",expense.id,"revision",revision+1),200);
            assertTrue(expenses.findById(expense.id).orElseThrow().voided);
            assertEquals(before+2,journal.count());
        } finally { expenses.deleteById(expense.id); }
    }
}
