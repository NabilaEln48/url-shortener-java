package com.eln.shortener.service;

import com.eln.shortener.dto.LinkDtos.CreateLinkRequest;
import com.eln.shortener.dto.LinkDtos.UpdateLinkRequest;
import com.eln.shortener.exception.ConflictException;
import com.eln.shortener.exception.GoneException;
import com.eln.shortener.exception.NotFoundException;
import com.eln.shortener.model.ClickEvent;
import com.eln.shortener.model.ShortLink;
import com.eln.shortener.repository.ClickEventRepository;
import com.eln.shortener.repository.ShortLinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShortLinkServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-22T15:00:00Z");

    @Mock ShortLinkRepository links;
    @Mock ClickEventRepository clicks;
    @Mock Base62CodeGenerator generator;

    private ShortLinkService service;

    @BeforeEach
    void setUp() {
        service = new ShortLinkService(links, clicks, generator,
                Clock.fixed(NOW, ZoneOffset.UTC));
        lenient().when(links.save(any(ShortLink.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private CreateLinkRequest request(String url, String alias, Instant expiresAt) {
        return new CreateLinkRequest(url, alias, "title", List.of("tag"), expiresAt);
    }

    @Test
    void createGeneratesCodeWhenNoAliasGiven() {
        when(generator.generate()).thenReturn("aB3x9Qz");
        when(links.existsByCode("aB3x9Qz")).thenReturn(false);

        ShortLink link = service.create(request("https://example.com/page", null, null));

        assertEquals("aB3x9Qz", link.getCode());
        assertEquals("https://example.com/page", link.getLongUrl());
        assertEquals(NOW, link.getCreatedAt());
        assertTrue(link.isEnabled());
    }

    @Test
    void createRetriesOnGeneratedCodeCollision() {
        when(generator.generate()).thenReturn("taken12", "free123");
        when(links.existsByCode("taken12")).thenReturn(true);
        when(links.existsByCode("free123")).thenReturn(false);

        ShortLink link = service.create(request("https://example.com", null, null));

        assertEquals("free123", link.getCode());
        verify(generator, times(2)).generate();
    }

    @Test
    void createWithCustomAliasKeepsAlias() {
        when(links.existsByCode("my-link")).thenReturn(false);

        ShortLink link = service.create(request("https://example.com", "my-link", null));

        assertEquals("my-link", link.getCode());
        verify(generator, never()).generate();
    }

    @Test
    void duplicateAliasConflicts() {
        when(links.existsByCode("taken")).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.create(request("https://example.com", "taken", null)));
    }

    @Test
    void reservedAndMalformedAliasesAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("https://example.com", "api", null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("https://example.com", "no spaces!", null)));
    }

    @Test
    void nonHttpUrlsAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("ftp://example.com/file", null, null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("example.com/no-scheme", null, null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("https://", null, null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("javascript:alert(1)", null, null)));
    }

    @Test
    void pastExpiryIsRejectedFutureExpiryAccepted() {
        assertThrows(IllegalArgumentException.class, () -> service.create(
                request("https://example.com", "past-exp", NOW.minusSeconds(60))));

        when(links.existsByCode("future-exp")).thenReturn(false);
        ShortLink link = service.create(
                request("https://example.com", "future-exp", NOW.plusSeconds(3600)));
        assertEquals(NOW.plusSeconds(3600), link.getExpiresAt());
    }

    @Test
    void resolveRecordsClickAndIncrementsCount() {
        ShortLink link = new ShortLink("abc1234", "https://example.com", null, null, null, NOW);
        when(links.findByCode("abc1234")).thenReturn(Optional.of(link));

        ShortLink resolved = service.resolve("abc1234", "https://referrer.example", "TestAgent/1.0");

        assertEquals(1, resolved.getClickCount());
        ArgumentCaptor<ClickEvent> captor = ArgumentCaptor.forClass(ClickEvent.class);
        verify(clicks).save(captor.capture());
        assertEquals(NOW, captor.getValue().getClickedAt());
        assertEquals("https://referrer.example", captor.getValue().getReferrer());
        assertEquals("TestAgent/1.0", captor.getValue().getUserAgent());
    }

    @Test
    void resolveUnknownCodeIsNotFound() {
        when(links.findByCode("missing")).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.resolve("missing", null, null));
        verify(clicks, never()).save(any());
    }

    @Test
    void resolveExpiredLinkIsGoneAndRecordsNoClick() {
        ShortLink link = new ShortLink("old1234", "https://example.com", null, null,
                NOW.minusSeconds(1), NOW.minusSeconds(3600));
        when(links.findByCode("old1234")).thenReturn(Optional.of(link));

        assertThrows(GoneException.class, () -> service.resolve("old1234", null, null));
        assertEquals(0, link.getClickCount());
        verify(clicks, never()).save(any());
    }

    @Test
    void resolveDisabledLinkIsGone() {
        ShortLink link = new ShortLink("off1234", "https://example.com", null, null, null, NOW);
        link.setEnabled(false);
        when(links.findByCode("off1234")).thenReturn(Optional.of(link));

        assertThrows(GoneException.class, () -> service.resolve("off1234", null, null));
        verify(clicks, never()).save(any());
    }

    @Test
    void toggleFlipsEnabled() {
        ShortLink link = new ShortLink("tog1234", "https://example.com", null, null, null, NOW);
        when(links.findById(1L)).thenReturn(Optional.of(link));

        assertFalse(service.toggle(1L).isEnabled());
        assertTrue(service.toggle(1L).isEnabled());
    }

    @Test
    void updateReplacesTitleTagsAndExpiry() {
        ShortLink link = new ShortLink("upd1234", "https://example.com", "old",
                List.of("a"), null, NOW);
        when(links.findById(2L)).thenReturn(Optional.of(link));

        ShortLink updated = service.update(2L, new UpdateLinkRequest(
                "new title", List.of("b", "c"), NOW.plusSeconds(7200), false));

        assertEquals("new title", updated.getTitle());
        assertEquals(List.of("b", "c"), updated.getTags());
        assertEquals(NOW.plusSeconds(7200), updated.getExpiresAt());
        assertFalse(updated.isEnabled());
    }

    @Test
    void deleteRemovesClicksThenLink() {
        ShortLink link = new ShortLink("del1234", "https://example.com", null, null, null, NOW);
        when(links.findById(3L)).thenReturn(Optional.of(link));

        service.delete(3L);

        verify(clicks).deleteByLink(link);
        verify(links).delete(link);
    }
}
