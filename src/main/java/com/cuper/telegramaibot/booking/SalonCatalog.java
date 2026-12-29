package com.cuper.telegramaibot.booking;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

public final class SalonCatalog {
    private SalonCatalog() {}

    public static final List<BookingProvider.ServiceInfo> SERVICES = List.of(
            service(1, "Маникюр без покрытия", 60, 1200),
            service(2, "Маникюр с гель-лаком", 120, 2200),
            service(3, "Снятие покрытия", 30, 400),
            service(4, "Укрепление ногтей", 30, 500),
            service(5, "Дизайн", 30, 200));

    private static BookingProvider.ServiceInfo service(long id, String name, int minutes, int price) {
        return new BookingProvider.ServiceInfo(id, name, minutes, BigDecimal.valueOf(price));
    }

    public static String menu() {
        return SERVICES.stream().map(s -> s.id() + ". " + s.name() + " — "
                + (s.id() == 5 ? "от " : "") + s.price() + " ₽").collect(Collectors.joining("\n"));
    }

    public static String parse(String text) {
        return SERVICES.stream().filter(s -> s.id().toString().equals(text)
                || s.name().equalsIgnoreCase(text)).map(BookingProvider.ServiceInfo::name)
                .findFirst().orElse(null);
    }
}
