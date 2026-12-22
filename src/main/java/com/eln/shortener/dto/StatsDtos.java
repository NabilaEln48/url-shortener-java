package com.eln.shortener.dto;

import java.time.LocalDate;
import java.util.List;

public final class StatsDtos {

    private StatsDtos() {}

    public record DayCount(LocalDate date, long clicks) {}

    public record ReferrerCount(String referrer, long clicks) {}

    public record LinkStatsResponse(
            Long linkId,
            String code,
            long totalClicks,
            long clicksToday,
            long clicksLast7Days,
            List<DayCount> clicksByDay,
            List<ReferrerCount> topReferrers) {}

    public record TopLink(String code, String longUrl, long clickCount) {}

    public record GlobalStatsResponse(
            long totalLinks,
            long activeLinks,
            long expiredLinks,
            long disabledLinks,
            long totalClicks,
            List<TopLink> topLinks) {}
}
