package com.eln.shortener.controller;

import com.eln.shortener.dto.StatsDtos.GlobalStatsResponse;
import com.eln.shortener.service.StatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatsService stats;

    public StatsController(StatsService stats) {
        this.stats = stats;
    }

    @GetMapping
    public GlobalStatsResponse globalStats() {
        return stats.globalStats();
    }
}
