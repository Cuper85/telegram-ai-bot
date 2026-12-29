package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.booking.BookingProperties;
import com.cuper.telegramaibot.entity.BookingDraft;
import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.repository.BookingDraftRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingDraftService {

    private final BookingDraftRepository bookingDraftRepository;
    private final BookingProperties bookingProperties;

    public BookingDraftService(BookingDraftRepository bookingDraftRepository, BookingProperties bookingProperties) {
        this.bookingDraftRepository = bookingDraftRepository;
        this.bookingProperties = bookingProperties;
    }

    public BookingDraft findByUser(BotUser user) {
        return bookingDraftRepository.findByUser(user).orElse(null);
    }

    @Transactional
    public BookingDraft getOrCreate(BotUser user) {

        BookingDraft draft = findByUser(user);

        if (draft != null) {
            return draft;
        }

        draft = new BookingDraft();
        draft.setUser(user);
        draft.setBookingMode(bookingProperties.getMode());

        return bookingDraftRepository.save(draft);
    }

    @Transactional
    public BookingDraft save(BookingDraft draft) {
        return bookingDraftRepository.save(draft);
    }

    @Transactional
    public void deleteByUser(BotUser user) {
        bookingDraftRepository.deleteByUser(user);
    }
}
