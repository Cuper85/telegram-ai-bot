package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.ScheduleRule;
import com.cuper.telegramaibot.entity.Specialist;
import com.cuper.telegramaibot.repository.*;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.*;
import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.CONFIRMED;
import static com.cuper.telegramaibot.entity.ScheduleRule.Kind.SHIFT;

@Service
public class WorkCalendar {
    private final ScheduleRuleRepository rules;
    private final BookingRequestRepository requests;
    private final Clock clock;

    public WorkCalendar(ScheduleRuleRepository rules, BookingRequestRepository requests, Clock clock) {
        this.rules = rules;
        this.requests = requests;
        this.clock = clock;
    }

    public record Window(LocalTime start, LocalTime end) {
        boolean fits(LocalTime at, int minutes) {
            return !at.isBefore(start) && Duration.between(at, end).toMinutes() >= minutes;
        }
    }

    // Replace the weekly shift, then subtract absences and the union of all breaks.
    public List<Window> windows(Specialist person, LocalDate day, List<ScheduleRule> rules) {
        if (!person.isActive()) return List.of();
        var applied = rules.stream().filter(r -> r.applies(person.getName(), day)).toList();
        if (applied.stream().anyMatch(ScheduleRule::absence)) return List.of();
        var custom = applied.stream().filter(r -> r.kind == SHIFT).findFirst();
        var weekly = person.getWeek().get(day.getDayOfWeek().getValue() - 1);
        if (custom.isEmpty() && weekly.equals("-")) return List.of();
        var shift = custom.map(r -> new Window(r.start, r.end))
                .orElseGet(() -> new Window(LocalTime.parse(weekly.substring(0,5)), LocalTime.parse(weekly.substring(6))));
        var free = new ArrayList<Window>();
        var cursor = shift.start();
        for (var r : applied.stream().filter(ScheduleRule::pause).sorted(Comparator.comparing(x -> x.start)).toList()) {
            if (!r.end.isAfter(cursor) || !r.start.isBefore(shift.end())) continue;
            if (r.start.isAfter(cursor)) free.add(new Window(cursor, r.start));
            cursor = r.end;
        }
        if (cursor.isBefore(shift.end())) free.add(new Window(cursor, shift.end()));
        return free;
    }

    public Map<String,List<Window>> forDay(List<Specialist> people, LocalDate day) {
        var periods = rules.findByFirstLessThanEqualAndLastGreaterThanEqual(day, day);
        var result = new LinkedHashMap<String,List<Window>>();
        for (var p : people) result.put(p.getName(), windows(p, day, periods));
        return result;
    }

    public void checkVisits(Specialist person) {
        var overrides = rules.findByStaff(person.getName());
        var now = LocalDateTime.now(clock);
        for (var row : requests.findBySpecialistAndStatusAndDesiredDateGreaterThanEqual(
                person.getName(), CONFIRMED, now.toLocalDate())) {
            if (row.start().plusMinutes(row.duration()).isAfter(now)
                    && windows(person, row.getDesiredDate(), overrides).stream()
                    .noneMatch(w -> w.fits(row.getDesiredTime(), row.duration()))) {
                throw new IllegalArgumentException("Сначала перенесите запись №" + row.getId() + " на "
                        + row.start().format(BookingRequestService.DATE_TIME) + ". Она выходит за пределы смены.");
            }
        }
    }
}
