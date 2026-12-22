package com.eln.shortener.service;

import com.eln.shortener.dto.LinkDtos.CreateLinkRequest;
import com.eln.shortener.dto.LinkDtos.UpdateLinkRequest;
import com.eln.shortener.exception.ConflictException;
import com.eln.shortener.exception.GoneException;
import com.eln.shortener.exception.NotFoundException;
import com.eln.shortener.model.ClickEvent;
import com.eln.shortener.model.LinkStatus;
import com.eln.shortener.model.ShortLink;
import com.eln.shortener.repository.ClickEventRepository;
import com.eln.shortener.repository.ShortLinkRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;

@Service
@Transactional
public class ShortLinkService {

    private static final int MAX_CODE_ATTEMPTS = 10;

    private final ShortLinkRepository links;
    private final ClickEventRepository clicks;
    private final Base62CodeGenerator generator;
    private final Clock clock;

    public ShortLinkService(ShortLinkRepository links, ClickEventRepository clicks,
                            Base62CodeGenerator generator, Clock clock) {
        this.links = links;
        this.clicks = clicks;
        this.generator = generator;
        this.clock = clock;
    }

    public ShortLink create(CreateLinkRequest req) {
        String longUrl = validateLongUrl(req.longUrl());
        Instant now = Instant.now(clock);
        validateExpiry(req.expiresAt(), now);
        String code = req.alias() != null && !req.alias().isBlank()
                ? claimAlias(req.alias().trim())
                : generateUniqueCode();
        ShortLink link = new ShortLink(code, longUrl, blankToNull(req.title()),
                req.tags(), req.expiresAt(), now);
        return links.save(link);
    }

    private String claimAlias(String alias) {
        if (!Base62CodeGenerator.isValidAlias(alias)) {
            throw new IllegalArgumentException(
                    "alias must be 3-32 characters of letters, digits, dash or underscore");
        }
        if (Base62CodeGenerator.isReserved(alias)) {
            throw new IllegalArgumentException("alias '" + alias + "' is reserved");
        }
        if (links.existsByCode(alias)) {
            throw new ConflictException("alias '" + alias + "' is already taken");
        }
        return alias;
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = generator.generate();
            if (!Base62CodeGenerator.isReserved(code) && !links.existsByCode(code)) {
                return code;
            }
        }
        throw new ConflictException("could not generate a unique code, please retry");
    }

    /**
     * Resolves a code for redirect and records the click.
     * Unknown code -> 404; expired or disabled -> 410 Gone.
     */
    public ShortLink resolve(String code, String referrer, String userAgent) {
        ShortLink link = links.findByCode(code)
                .orElseThrow(() -> new NotFoundException("no link with code '" + code + "'"));
        Instant now = Instant.now(clock);
        LinkStatus status = link.statusAt(now);
        if (status == LinkStatus.DISABLED) {
            throw new GoneException("link '" + code + "' is disabled");
        }
        if (status == LinkStatus.EXPIRED) {
            throw new GoneException("link '" + code + "' expired at " + link.getExpiresAt());
        }
        clicks.save(new ClickEvent(link, now, referrer, userAgent));
        link.recordClick();
        return links.save(link);
    }

    @Transactional(readOnly = true)
    public Page<ShortLink> list(String q, LinkStatus status, Pageable pageable) {
        String query = (q == null || q.isBlank()) ? null : "%" + q.trim().toLowerCase() + "%";
        Instant now = Instant.now(clock);
        Boolean enabled = null;
        Instant expiresBefore = null;
        Instant notExpiredAt = null;
        if (status == LinkStatus.ACTIVE) {
            enabled = true;
            notExpiredAt = now;
        } else if (status == LinkStatus.EXPIRED) {
            enabled = true;
            expiresBefore = now;
        } else if (status == LinkStatus.DISABLED) {
            enabled = false;
        }
        return links.search(query, enabled, expiresBefore, notExpiredAt, pageable);
    }

    @Transactional(readOnly = true)
    public ShortLink getById(Long id) {
        return links.findById(id)
                .orElseThrow(() -> new NotFoundException("no link with id " + id));
    }

    @Transactional(readOnly = true)
    public ShortLink getByCode(String code) {
        return links.findByCode(code)
                .orElseThrow(() -> new NotFoundException("no link with code '" + code + "'"));
    }

    public ShortLink update(Long id, UpdateLinkRequest req) {
        ShortLink link = getById(id);
        Instant now = Instant.now(clock);
        validateExpiry(req.expiresAt(), now);
        link.setTitle(blankToNull(req.title()));
        link.setTags(req.tags());
        link.setExpiresAt(req.expiresAt());
        if (req.enabled() != null) {
            link.setEnabled(req.enabled());
        }
        link.setUpdatedAt(now);
        return links.save(link);
    }

    public ShortLink toggle(Long id) {
        ShortLink link = getById(id);
        link.setEnabled(!link.isEnabled());
        link.setUpdatedAt(Instant.now(clock));
        return links.save(link);
    }

    public void delete(Long id) {
        ShortLink link = getById(id);
        clicks.deleteByLink(link);
        links.delete(link);
    }

    static String validateLongUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("longUrl is required");
        }
        String url = raw.trim();
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("longUrl is not a valid URL");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException("longUrl must start with http:// or https://");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("longUrl must contain a host");
        }
        return url;
    }

    private static void validateExpiry(Instant expiresAt, Instant now) {
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            throw new IllegalArgumentException("expiresAt must be in the future");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
