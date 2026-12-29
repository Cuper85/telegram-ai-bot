package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.entity.Specialist;
import com.cuper.telegramaibot.repository.BookingRequestRepository;
import com.cuper.telegramaibot.repository.SpecialistRepository;
import jakarta.annotation.PostConstruct;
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

    public AppointmentSchedule(BookingRequestRepository requests, SpecialistRepository staff, Clock clock) {
        this.requests = requests;
        this.staff = staff;
        this.clock = clock;
    }

    @PostConstruct
    void registerStaff() {
        for (String name : SalonCatalog.STAFF) {
            if (!staff.existsById(name)) staff.save(new Specialist(name));
        }
    }

    private List<String> candidates(String service, String preferred) {
        return SalonCatalog.qualified(service).stream()
                .filter(name -> preferred == null || preferred.equals(name)).toList();
    }

    private Optional<String> available(List<String> names, List<BookingRequest> busy,
                                       LocalDateTime start, int minutes, Long original) {
        LocalDateTime end = start.plusMinutes(minutes);
        if (!start.isAfter(LocalDateTime.now(clock)) || start.toLocalTime().isBefore(OPEN)
                || end.isAfter(start.toLocalDate().atTime(CLOSE))) return Optional.empty();
        // Old confirmed visits have no staff allocation. Conservatively block the interval.
        return names.stream().filter(name -> busy.stream().noneMatch(other ->
                !other.getId().equals(original)
                        && (other.getSpecialist() == null || other.getSpecialist().equals(name))
                        && start.isBefore(other.start().plusMinutes(other.duration()))
                        && other.start().isBefore(end))).findFirst();
    }

    public List<LocalTime> suggestions(BookingDraft draft) {
        var day = draft.getDesiredDate();
        var busy = requests.findByDesiredDateAndStatus(day, CONFIRMED);
        var names = candidates(draft.getService(), draft.getSpecialist());
        var slots = new ArrayList<LocalTime>();
        for (LocalTime time = OPEN; time.isBefore(CLOSE); time = time.plusMinutes(30)) {
            if (available(names, busy, day.atTime(time), SalonCatalog.duration(draft.getService()),
                    draft.getOriginalId()).isPresent()) slots.add(time);
        }
        return slots;
    }

    public boolean canRequest(BookingDraft draft, LocalTime time) {
        return available(candidates(draft.getService(), draft.getSpecialist()),
                requests.findByDesiredDateAndStatus(draft.getDesiredDate(), CONFIRMED),
                draft.getDesiredDate().atTime(time), SalonCatalog.duration(draft.getService()),
                draft.getOriginalId()).isPresent();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<String> assign(BookingRequest request) {
        var names = candidates(request.getService(), request.getSpecialist());
        if (names.isEmpty()) return Optional.empty();
        // Serialize decisions for a given specialist, including days with no appointments yet.
        // Lock in consistent order, then re-read the calendar under READ COMMITTED.
        if (staff.findByNameInOrderByName(names).size() != names.size()) return Optional.empty();
        return available(names, requests.findByDesiredDateAndStatus(request.getDesiredDate(), CONFIRMED),
                request.start(), request.duration(), request.getOriginalId());
    }
}
