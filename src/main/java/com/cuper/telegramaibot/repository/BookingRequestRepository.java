package com.cuper.telegramaibot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.cuper.telegramaibot.entity.BookingRequest;
import org.springframework.stereotype.Repository;

@Repository
public interface BookingRequestRepository extends JpaRepository<BookingRequest, Long> {
}
