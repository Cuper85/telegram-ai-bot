package com.cuper.telegramaibot.booking;

import org.springframework.stereotype.Component;


import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Component
public class MockBookingProvider implements BookingProvider {

    @Override
    public List<ServiceInfo> getServices() {
        return SalonCatalog.SERVICES;
    }

    @Override
    public List<StaffInfo> getStaff(Long serviceId) {
        return List.of(
                new StaffInfo(1L, "Анна"),
                new StaffInfo(2L, "Мария")
        );
    }

    @Override
    public List<AvailableSlot> getAvailableSlots(Long serviceId, Long staffId, LocalDate date) {
        if (date.isBefore(LocalDate.now())) {
            return List.of();
        }

        return List.of(
                new AvailableSlot(date.atTime(10, 0), date.atTime(11, 0)),
                new AvailableSlot(date.atTime(12, 0), date.atTime(13, 0)),
                new AvailableSlot(date.atTime(14, 0), date.atTime(15, 0)),
                new AvailableSlot(date.atTime(16, 0), date.atTime(17, 0))
        );
    }

    @Override
    public BookingResult createBooking(BookingData booking) {
        String bookingId = "TEST-" + UUID.randomUUID();
        return new BookingResult(true, bookingId, "ТЕСТОВАЯ ЗАПИСЬ. Реальная запись в YCLIENTS не создана.");
    }
}
