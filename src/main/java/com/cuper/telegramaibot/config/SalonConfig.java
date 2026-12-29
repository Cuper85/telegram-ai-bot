package com.cuper.telegramaibot.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import java.time.Clock;
import java.time.ZoneId;

@Configuration
@EnableScheduling
public class SalonConfig {
    @Bean
    Clock salonClock(@Value("${booking.zone}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
