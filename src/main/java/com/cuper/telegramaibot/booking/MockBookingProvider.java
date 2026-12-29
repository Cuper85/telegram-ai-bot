package com.cuper.telegramaibot.booking;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Component
public class MockBookingProvider implements BookingProvider {

    @Override
    public List<ServiceInfo> getServices() {
        return List.of(
                new ServiceInfo(1L, "Маникюр без покрытия", 60, new BigDecimal("1200")),
                new ServiceInfo(2L, "Маникюр с гель-лаком", 120, new BigDecimal("2200")),
                new ServiceInfo(3L, "Снятие покрытия", 30, new BigDecimal("400")),
                new ServiceInfo(4L, "Укрепление ногтей", 30, new BigDecimal("500")),
                new ServiceInfo(5L, "Дизайн", 30, new BigDecimal("200"))
        );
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
