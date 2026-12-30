package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.StaffEvent;
import com.cuper.telegramaibot.repository.StaffEventRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class StaffJournal {
    private final StaffEventRepository events;
    private final Clock clock;
    public StaffJournal(StaffEventRepository events, Clock clock) { this.events = events; this.clock = clock; }

    public void log(String operation, String subject) {
        var actor = SecurityContextHolder.getContext().getAuthentication();
        var role = actor.getAuthorities().stream().map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_")).findFirst().orElseThrow().substring(5);
        write(actor.getName(), role, operation, subject);
    }

    public void telegram(boolean accepted, Long id) {
        write("Telegram", "MANAGER", accepted ? "Подтверждение заявки" : "Отклонение заявки", "№ " + id);
    }

    private void write(String login, String role, String action, String subject) {
        var event = new StaffEvent();
        event.actor = login;
        event.positionName = role;
        event.occurred = clock.instant();
        event.operation = action;
        event.subject = subject;
        events.save(event);
    }
}
