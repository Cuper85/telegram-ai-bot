package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.entity.BotUser;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BookingRequestRepository extends JpaRepository<BookingRequest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<BookingRequest> findLockedById(Long id);

    List<BookingRequest> findTop20ByNotifyAtLessThanEqualOrderByNotifyAt(Instant now);
    List<BookingRequest> findTop5ByUserOrderByIdDesc(BotUser user);
    List<BookingRequest> findTop20ByStatusOrderByIdAsc(BookingRequest.BookingStatus status);
}
