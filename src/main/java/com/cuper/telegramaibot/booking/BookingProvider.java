package com.cuper.telegramaibot.booking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface BookingProvider {

    // Получить список услуг салона
    List<ServiceInfo> getServices();

    // Получить список мастеров, которые выполняют услугу
    List<StaffInfo> getStaff(Long serviceId);

    // Получить свободные временные интервалы
    List<AvailableSlot> getAvailableSlots(Long serviceId, Long staffId, LocalDate date);

    // Создать запись
    BookingResult createBooking(BookingData booking);


    record ServiceInfo(Long id, String name, Integer durationMinutes, BigDecimal price) {}

    record StaffInfo(Long id, String name) {}

    record AvailableSlot(LocalDateTime startAt, LocalDateTime endAt) {}

    record BookingData(Long serviceId, Long staffId, String clientName, String phone, LocalDateTime startAt) {}

    record BookingResult(boolean success, String bookingId, String message) {}
}
