package com.eln.shortener.service;

import com.eln.shortener.dto.StatsDtos.GlobalStatsResponse;
import com.eln.shortener.dto.StatsDtos.LinkStatsResponse;
import com.eln.shortener.model.ClickEvent;
import com.eln.shortener.model.ShortLink;
import com.eln.shortener.repository.ClickEventRepository;
import com.eln.shortener.repository.ShortLinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-22T15:00:00Z");

    @Mock ShortLinkRepository links;
    @Mock ClickEventRepository clicks;

    private StatsService stats;

    @BeforeEach
    void setUp() {
        stats = new StatsService(links, clicks, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void linkStatsCountsAndZeroFillsByDaySeries() {
        ShortLink link = new ShortLink("stat123", "https://example.com", null, null, null, NOW);
        when(links.findById(1L)).thenReturn(Optional.of(link));
        when(clicks.countByLink(link)).thenReturn(10L);
        when(clicks.countByLinkAndClickedAtGreaterThanEqual(eq(link),
                eq(Instant.parse("2026-12-22T00:00:00Z")))).thenReturn(3L);
        when(clicks.countByLinkAndClickedAtGreaterThanEqual(eq(link),
                eq(Instant.parse("2026-12-16T00:00:00Z")))).thenReturn(6L);
        when(clicks.findByLinkAndClickedAtGreaterThanEqualOrderByClickedAtAsc(eq(link), any()))
                .thenReturn(List.of(
                        new ClickEvent(link, Instant.parse("2026-12-20T10:00:00Z"), null, null),
                        new ClickEvent(link, Instant.parse("2026-12-22T09:00:00Z"), null, null),
                        new ClickEvent(link, Instant.parse("2026-12-22T11:00:00Z"), null, null),
                        new ClickEvent(link, Instant.parse("2026-12-22T14:00:00Z"), null, null)));
        when(clicks.topReferrers(eq(link), any(Pageable.class))).thenReturn(List.of(
                new Object[]{"https://news.example", 4L},
                new Object[]{null, 2L}));

        LinkStatsResponse result = stats.linkStats(1L);

        assertEquals(10, result.totalClicks());
        assertEquals(3, result.clicksToday());
        assertEquals(6, result.clicksLast7Days());
        assertEquals(7, result.clicksByDay().size());
        assertEquals(LocalDate.parse("2026-12-16"), result.clicksByDay().get(0).date());
        assertEquals(0, result.clicksByDay().get(0).clicks());
        assertEquals(1, result.clicksByDay().get(4).clicks());
        assertEquals(LocalDate.parse("2026-12-22"), result.clicksByDay().get(6).date());
        assertEquals(3, result.clicksByDay().get(6).clicks());
        assertEquals("https://news.example", result.topReferrers().get(0).referrer());
        assertEquals("(direct)", result.topReferrers().get(1).referrer());
    }

    @Test
    void globalStatsAggregatesCountsAndTopLinks() {
        ShortLink popular = new ShortLink("pop1234", "https://example.com/pop", null, null, null, NOW);
        popular.setClickCount(42);
        when(links.count()).thenReturn(9L);
        when(links.countActive(NOW)).thenReturn(6L);
        when(links.countByEnabledTrueAndExpiresAtLessThanEqual(NOW)).thenReturn(2L);
        when(links.countByEnabledFalse()).thenReturn(1L);
        when(links.sumClickCount()).thenReturn(57L);
        when(links.findTop5ByOrderByClickCountDescCreatedAtAsc()).thenReturn(List.of(popular));

        GlobalStatsResponse result = stats.globalStats();

        assertEquals(9, result.totalLinks());
        assertEquals(6, result.activeLinks());
        assertEquals(2, result.expiredLinks());
        assertEquals(1, result.disabledLinks());
        assertEquals(57, result.totalClicks());
        assertEquals("pop1234", result.topLinks().get(0).code());
        assertEquals(42, result.topLinks().get(0).clickCount());
    }
}
