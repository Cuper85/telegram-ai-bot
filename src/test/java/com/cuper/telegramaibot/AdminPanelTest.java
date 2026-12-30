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
}
