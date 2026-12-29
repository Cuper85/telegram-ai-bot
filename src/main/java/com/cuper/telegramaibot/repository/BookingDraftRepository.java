package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BotUser;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BookingDraftRepository extends JpaRepository<BookingDraft, Long> {

    Optional<BookingDraft> findByUser(BotUser user);

    void deleteByUser(BotUser user);
}
