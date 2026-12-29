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

    public static final List<String> STAFF = List.of("Анна", "Мария", "Екатерина");
    public static final String ANYONE = "Любой мастер";

    public static List<String> qualified(String service) {
        return switch (service) {
            case "Маникюр без покрытия" -> List.of("Анна", "Мария");
            case "Маникюр с гель-лаком" -> List.of("Анна", "Екатерина");
            case "Снятие покрытия" -> STAFF;
            case "Укрепление ногтей" -> List.of("Екатерина");
            case "Дизайн" -> List.of("Мария");
            default -> List.of();
        };
    }

    public static int duration(String service) {
        return SERVICES.stream().filter(s -> s.name().equals(service))
                .mapToInt(BookingProvider.ServiceInfo::durationMinutes).findFirst().orElse(120);
    }

    public static String menu() {
        return SERVICES.stream().map(s -> s.id() + ". " + s.name() + " — "
                + (s.id() == 5 ? "от " : "") + s.price() + " ₽ · " + s.durationMinutes() + " мин").collect(Collectors.joining("\n"));
    }

    public static String parse(String text) {
        return SERVICES.stream().filter(s -> s.id().toString().equals(text)
                || s.name().equalsIgnoreCase(text)).map(BookingProvider.ServiceInfo::name)
                .findFirst().orElse(null);
    }
}
