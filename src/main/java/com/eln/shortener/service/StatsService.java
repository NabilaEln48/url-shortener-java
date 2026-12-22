package com.eln.shortener.service;

import com.eln.shortener.dto.StatsDtos.DayCount;
import com.eln.shortener.dto.StatsDtos.GlobalStatsResponse;
import com.eln.shortener.dto.StatsDtos.LinkStatsResponse;
import com.eln.shortener.dto.StatsDtos.ReferrerCount;
import com.eln.shortener.dto.StatsDtos.TopLink;
import com.eln.shortener.exception.NotFoundException;
import com.eln.shortener.model.ClickEvent;
import com.eln.shortener.model.ShortLink;
import com.eln.shortener.repository.ClickEventRepository;
import com.eln.shortener.repository.ShortLinkRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class StatsService {

    private final ShortLinkRepository links;
    private final ClickEventRepository clicks;
    private final Clock clock;

    public StatsService(ShortLinkRepository links, ClickEventRepository clicks, Clock clock) {
        this.links = links;
        this.clicks = clicks;
        this.clock = clock;
    }

    /** Per-link stats. Day boundaries are UTC; the by-day series covers the last
     *  7 days including today, zero-filled. */
    public LinkStatsResponse linkStats(Long linkId) {
        ShortLink link = links.findById(linkId)
                .orElseThrow(() -> new NotFoundException("no link with id " + linkId));
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        Instant startOfToday = today.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant startOfWindow = today.minusDays(6).atStartOfDay(ZoneOffset.UTC).toInstant();

        long total = clicks.countByLink(link);
        long clicksToday = clicks.countByLinkAndClickedAtGreaterThanEqual(link, startOfToday);
        long clicksLast7Days = clicks.countByLinkAndClickedAtGreaterThanEqual(link, startOfWindow);

        Map<LocalDate, Long> byDay = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            byDay.put(today.minusDays(i), 0L);
        }
        for (ClickEvent event : clicks.findByLinkAndClickedAtGreaterThanEqualOrderByClickedAtAsc(link, startOfWindow)) {
            LocalDate day = LocalDate.ofInstant(event.getClickedAt(), ZoneOffset.UTC);
            byDay.computeIfPresent(day, (d, count) -> count + 1);
        }
        List<DayCount> series = new ArrayList<>();
        byDay.forEach((day, count) -> series.add(new DayCount(day, count)));

        List<ReferrerCount> referrers = clicks.topReferrers(link, PageRequest.of(0, 5)).stream()
                .map(row -> new ReferrerCount(
                        row[0] == null ? "(direct)" : (String) row[0],
                        ((Number) row[1]).longValue()))
                .toList();

        return new LinkStatsResponse(link.getId(), link.getCode(), total,
                clicksToday, clicksLast7Days, series, referrers);
    }

    public GlobalStatsResponse globalStats() {
        Instant now = Instant.now(clock);
        List<TopLink> top = links.findTop5ByOrderByClickCountDescCreatedAtAsc().stream()
                .map(l -> new TopLink(l.getCode(), l.getLongUrl(), l.getClickCount()))
                .toList();
        return new GlobalStatsResponse(
                links.count(),
                links.countActive(now),
                links.countByEnabledTrueAndExpiresAtLessThanEqual(now),
                links.countByEnabledFalse(),
                links.sumClickCount(),
                top);
    }
}
