package com.eln.shortener.config;

import com.eln.shortener.model.ShortLink;
import com.eln.shortener.repository.ShortLinkRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Seeds a few example links on first start (empty database only). */
@Component
public class DataInitializer implements CommandLineRunner {

    private final ShortLinkRepository links;
    private final Clock clock;

    public DataInitializer(ShortLinkRepository links, Clock clock) {
        this.links = links;
        this.clock = clock;
    }

    @Override
    public void run(String... args) {
        if (links.count() > 0) {
            return;
        }
        Instant now = Instant.now(clock);
        links.saveAll(List.of(
                new ShortLink("spring", "https://spring.io", "Spring framework home",
                        List.of("java", "spring"), null, now),
                new ShortLink("java-docs", "https://docs.oracle.com/en/java/javase/21/",
                        "Java 21 documentation", List.of("java", "docs"), null, now),
                new ShortLink("eln-github", "https://github.com/NabilaEln48",
                        "ELN on GitHub", List.of("github"), null, now)));
    }
}
