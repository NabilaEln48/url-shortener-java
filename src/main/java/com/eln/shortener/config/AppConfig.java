package com.eln.shortener.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class AppConfig {

    /** Single clock for expiry/click timestamps so tests can pin time. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
