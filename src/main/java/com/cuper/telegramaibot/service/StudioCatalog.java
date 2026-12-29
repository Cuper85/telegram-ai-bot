package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.booking.SalonCatalog;
import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.*;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class StudioCatalog {
    private final SpecialistRepository people;
    private final OfferingRepository offerings;
    private final StudioRepository studio;
    private final TransactionTemplate tx;

    public StudioCatalog(SpecialistRepository people, OfferingRepository offerings,
                         StudioRepository studio, TransactionTemplate tx) {
        this.people = people;
        this.offerings = offerings;
        this.studio = studio;
        this.tx = tx;
    }

    @PostConstruct
    void firstRun() {
        tx.executeWithoutResult(status -> {
            if (studio.existsById(1L)) return;
            for (var name : SalonCatalog.STAFF) {
                if (!people.existsById(name)) people.save(new Specialist(name));
            }
            for (var item : SalonCatalog.SERVICES) {
                var row = new Offering(item.id(), item.name());
                row.configure(item.price().intValueExact(), item.durationMinutes(), item.id() == 5, true,
                        SalonCatalog.qualified(item.name()));
                offerings.save(row);
            }
            studio.save(new Studio());
        });
    }

    // Schedule changes and final decisions must see the same catalogue and shifts.
    long lockRevision() { return studio.findLockedById(1L).orElseThrow().getRevision(); }

    public Studio settings() { return studio.findById(1L).orElseThrow(); }
    public List<Offering> items() { return offerings.findAllByOrderById(); }
    public List<Offering> bookable() {
        var peopleNow = activeNames();
        return items().stream().filter(o -> o.isActive() && !Collections.disjoint(peopleNow, o.getStaff())).toList();
    }
    private Set<String> activeNames() {
        return people.findAll().stream().filter(Specialist::isActive).map(Specialist::getName).collect(Collectors.toSet());
    }
    public List<String> qualified(String name) {
        Set<String> active = activeNames();
        return offerings.findByName(name).filter(Offering::isActive).stream()
                .flatMap(o -> o.getStaff().stream()).filter(active::contains).toList();
    }
    public int duration(String name) {
        return offerings.findByName(name).map(Offering::getMinutes).orElseGet(() -> SalonCatalog.duration(name));
    }
    public String menu() {
        String menu = bookable().stream().map(s -> s.getId() + ". " + s.getName() + " — "
                + (s.isStartingAt() ? "от " : "") + s.getPrice() + " ₽ · " + s.getMinutes() + " мин")
                .collect(Collectors.joining("\n"));
        return menu.isEmpty() ? "Сейчас нет доступных услуг." : menu;
    }
    public String parse(String text) {
        return bookable().stream().filter(s -> s.getId().toString().equals(text)
                || s.getName().equalsIgnoreCase(text)).map(Offering::getName).findFirst().orElse(null);
    }
}
