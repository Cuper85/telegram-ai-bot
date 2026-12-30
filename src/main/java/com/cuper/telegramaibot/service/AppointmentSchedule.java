package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.entity.Specialist;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import com.cuper.telegramaibot.repository.SpecialistRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.CONFIRMED;

@Service
public class AppointmentSchedule {
    private static final LocalTime OPEN = LocalTime.of(10, 0), CLOSE = LocalTime.of(21, 0);
    private final BookingRequestRepository requests;
    private final SpecialistRepository staff;
    private final Clock clock;
    private final StudioCatalog catalog;
    private final WorkCalendar work;

    public AppointmentSchedule(BookingRequestRepository requests, SpecialistRepository staff, Clock clock, StudioCatalog catalog, WorkCalendar work) {
        this.work = work;
        this.requests = requests;
        this.staff = staff;
        this.clock = clock;
        this.catalog = catalog;
    }

    private List<Specialist> candidates(String service, String preferred, boolean lock) {
        var names = catalog.qualified(service).stream()
                .filter(name -> preferred == null || preferred.equals(name)).toList();
        if (names.isEmpty()) return List.of();
        var candidates = lock ? staff.findByNameInOrderByName(names) : staff.findAllById(names);
        return candidates.stream().sorted(Comparator.comparingInt(person -> names.indexOf(person.getName()))).toList();
    }

    private Optional<String> available(Map<String,List<WorkCalendar.Window>> windows, List<BookingRequest> busy,
                                       LocalDateTime start, int minutes, Long original) {
        LocalDateTime end = start.plusMinutes(minutes);
        if (!start.isAfter(LocalDateTime.now(clock)) || start.toLocalTime().isBefore(OPEN)
                || end.isAfter(start.toLocalDate().atTime(CLOSE))) return Optional.empty();
        // Old confirmed visits have no staff allocation. Conservatively block the interval.
        return windows.entrySet().stream()
                .filter(p -> p.getValue().stream().anyMatch(w -> w.fits(start.toLocalTime(), minutes)))
                .map(Map.Entry::getKey)
                .filter(name -> busy.stream().noneMatch(other ->
                !other.getId().equals(original)
                        && (other.getSpecialist() == null || other.getSpecialist().equals(name))
                        && start.isBefore(other.start().plusMinutes(other.duration()))
                        && other.start().isBefore(end))).findFirst();
    }

    public int duration(BookingDraft draft) {
        if (draft.getOriginalId() != null) {
            var previous = requests.findById(draft.getOriginalId());
            if (previous.isPresent()) return previous.get().duration();
        }
        return catalog.duration(draft.getService());
    }

    public List<LocalTime> suggestions(BookingDraft draft) {
        var day = draft.getDesiredDate();
        var busy = requests.findByDesiredDateAndStatus(day, CONFIRMED);
        var names = candidates(draft.getService(), draft.getSpecialist(), false);
        var slots = new ArrayList<LocalTime>();
        int minutes = duration(draft);
        // An administrative decline isn't a reservation. Hide it only from this client's
        // suggestions for the same service and staff choice, never from the shared calendar.
        var omitted = new HashSet<LocalTime>();
        if (draft.getUser() != null) {
            requests.findByUserAndDesiredDateAndServiceAndStatus(draft.getUser(), day, draft.getService(),
                            BookingRequest.BookingStatus.CANCELLED).stream()
                    .filter(BookingRequest::isDeclined)
                    .filter(r -> Objects.equals(r.getSpecialist(), draft.getSpecialist()))
                    .forEach(r -> omitted.add(r.getDesiredTime()));
        }
        // A shift or a previous visit can end off the half-hour grid. Include the
        // start of each such gap so a procedure that fits exactly is still offered.
        var starts = new TreeSet<LocalTime>();
        for (LocalTime time = OPEN; time.isBefore(CLOSE); time = time.plusMinutes(30)) starts.add(time);
        var windows = work.forDay(names, day);
        windows.values().forEach(list -> list.forEach(window -> starts.add(window.start())));
        for (var r : busy) {
            if (r.getSpecialist() == null || names.stream().anyMatch(p -> p.getName().equals(r.getSpecialist()))) {
                starts.add(r.start().plusMinutes(r.duration()).toLocalTime());
            }
            if (r.getId().equals(draft.getOriginalId())
                    && (draft.getSpecialist() == null || draft.getSpecialist().equals(r.getSpecialist()))) {
                omitted.add(r.getDesiredTime());
            }
        }
        for (LocalTime time : starts) {
            if (!omitted.contains(time) && available(windows, busy, day.atTime(time), minutes,
                    draft.getOriginalId()).isPresent()) slots.add(time);
        }
        return slots;
    }

    public boolean canRequest(BookingDraft draft, LocalTime time) {
        return available(work.forDay(candidates(draft.getService(), draft.getSpecialist(), false), draft.getDesiredDate()),
                requests.findByDesiredDateAndStatus(draft.getDesiredDate(), CONFIRMED),
                draft.getDesiredDate().atTime(time), duration(draft),
                draft.getOriginalId()).isPresent();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<String> assign(BookingRequest request) {
        catalog.lockRevision();
        var names = candidates(request.getService(), request.getSpecialist(), true);
        if (names.isEmpty()) return Optional.empty();
        // Serialize decisions for a given specialist, including days with no appointments yet.
        // Lock in consistent order, then re-read the calendar under READ COMMITTED.
        return available(work.forDay(names, request.getDesiredDate()), requests.findByDesiredDateAndStatus(request.getDesiredDate(), CONFIRMED),
                request.start(), request.duration(), request.getOriginalId());
    }
}
