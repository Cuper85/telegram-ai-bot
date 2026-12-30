package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.BookingRequest;
import com.cuper.telegramaibot.entity.BotUser;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface BookingRequestRepository extends JpaRepository<BookingRequest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<BookingRequest> findLockedById(Long id);

    List<BookingRequest> findTop20ByNotifyAtLessThanEqualOrderByNotifyAt(Instant now);
    @Query("select r.originalId from BookingRequest r where r.id = ?1")
    Optional<Long> originalFor(Long id);

    Optional<BookingRequest> findByOriginalIdAndStatus(Long id, BookingRequest.BookingStatus status);
    List<BookingRequest> findBySpecialistAndStatusAndDesiredDateGreaterThanEqual(String name, BookingRequest.BookingStatus status, LocalDate date);
    @Query("select r from BookingRequest r join fetch r.user order by r.id desc")
    List<BookingRequest> forAdmin();
    List<BookingRequest> findBySpecialistAndStatus(String name, BookingRequest.BookingStatus status);
    boolean existsByUserAndServiceAndIdGreaterThan(BotUser user, String service, Long id);
    List<BookingRequest> findByUserAndDesiredDateAndServiceAndStatus(
            BotUser user, LocalDate day, String service, BookingRequest.BookingStatus status);
    List<BookingRequest> findByStatusAndDesiredDateGreaterThanEqual(BookingRequest.BookingStatus status, LocalDate date);
    List<BookingRequest> findByDesiredDateAndStatus(LocalDate date, BookingRequest.BookingStatus status);
    List<BookingRequest> findTop20ByRemindAtLessThanEqualAndNotifyAtIsNullOrderByRemindAt(Instant now);
    List<BookingRequest> findByUserOrderByIdDesc(BotUser user, org.springframework.data.domain.Pageable page);
    List<BookingRequest> findTop20ByStatusOrderByIdAsc(BookingRequest.BookingStatus status);
}
