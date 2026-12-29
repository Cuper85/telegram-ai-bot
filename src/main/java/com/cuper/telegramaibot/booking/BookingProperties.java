package com.cuper.telegramaibot.booking;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "booking")
public class BookingProperties {

    private BookingMode mode = BookingMode.MANUAL;

    public BookingMode getMode() {
        return mode;
    }

    public void setMode(BookingMode mode) {
        this.mode = mode;
    }
}
