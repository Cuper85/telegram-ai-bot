package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.*;
import com.cuper.telegramaibot.repository.*;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.cuper.telegramaibot.entity.BookingRequest.BookingStatus.CONFIRMED;

@Service
public class CrmService {
    private final BookingRequestRepository visits;
    private final PaymentRepository payments;
    private final UserRepository users;
    private final StudioCatalog catalog;
    private final Clock clock;

    public CrmService(BookingRequestRepository visits, PaymentRepository payments, UserRepository users,
                      StudioCatalog catalog, Clock clock) {
        this.visits = visits;
        this.payments = payments;
        this.users = users;
        this.catalog = catalog;
        this.clock = clock;
    }

    // Compute points from the net amount of each account, once per active visit.
    // Exclude the current sale: it must not finance its own discount.
    public long balance(BotUser client, Long excludeId) {
        var rows = visits.findByUserOrderByIdDesc(client, Pageable.unpaged()).stream()
                .filter(v -> v.getStatus() == CONFIRMED && !v.getId().equals(excludeId)).toList();
        if (rows.isEmpty()) return 0;
        var amounts = payments.findByAccountIn(rows.stream().map(BookingRequest::account).toList()).stream()
                .collect(Collectors.groupingBy(p -> p.account, Collectors.summingLong(p -> p.amount)));
        return rows.stream().mapToLong(v -> amounts.getOrDefault(v.account(), 0L) * v.rewardRate() / 100
                - v.redeemed()).sum();
    }

    public void validateRedemption(BookingRequest row, int points, int subtotal) {
        if (Boolean.FALSE.equals(row.getAttended())) throw new IllegalArgumentException("Отмечена неявка.");
        // Serialize operations across different visits for this client, including refunds.
        users.findLockedById(row.getUser().getId()).orElseThrow();
        if (points == row.redeemed() && points == 0) return;
        long cap = (long) subtotal * catalog.settings().spendPercent() / 100;
        if (points < 0 || (points > row.redeemed() && (row.getStatus() != CONFIRMED ||
                points > cap || points > balance(row.getUser(), row.getId())))) {
            throw new IllegalArgumentException("Проверьте баланс бонусов и лимит списания.");
        }
        if (points > cap && subtotal < (row.price() == null ? 0 : row.price() - row.discount())) {
            throw new IllegalArgumentException("Уменьшите списание бонусов с учётом скидки.");
        }
        row.setRedeemed(points);
    }

    private BookingRequest completedSlot(long id) {
        var row = visits.findLockedById(id).orElseThrow(() -> new IllegalArgumentException("Визит не найден."));
        if (row.getStatus() != CONFIRMED || row.start().plusMinutes(row.duration()).isAfter(LocalDateTime.now(clock))) {
            throw new IllegalArgumentException("Отметка доступна после окончания подтверждённого визита.");
        }
        return row;
    }

    @Transactional
    public void finish(long id, boolean attended) {
        var row = completedSlot(id);
        if (row.getAttended() != null) throw new IllegalArgumentException("Посещение уже отмечено.");
        users.findLockedById(row.getUser().getId()).orElseThrow();
        if (!attended && payments.findByAccountOrderById(row.account()).stream().mapToLong(p -> p.amount).sum() > 0)
            throw new IllegalArgumentException("Перед отметкой неявки оформите возврат.");
        row.finishVisit(attended, catalog.settings().earnPercent());
    }

    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public void rate(Long actor, long id, int score, String text) {
        var row = completedSlot(id);
        if (!Boolean.TRUE.equals(row.getAttended()) || (actor != null && !actor.equals(row.getUser().getTelegramId())))
            throw new IllegalArgumentException("Отзыв недоступен.");
        if (score < 1 || score > 5) throw new IllegalArgumentException("Выберите оценку от 1 до 5.");
        String comment = Objects.toString(text, "").strip();
        if (comment.length() > 800 || comment.indexOf(0) >= 0) throw new IllegalArgumentException("Отзыв до 800 символов.");
        if (row.getRating() != null && (actor == null || row.getRating() != score || comment.isBlank()
                || row.getFeedback() != null)) throw new IllegalArgumentException("Отзыв уже сохранён.");
        row.review(score, comment.isBlank() ? null : comment);
    }
}
