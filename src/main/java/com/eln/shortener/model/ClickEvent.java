package com.eln.shortener.model;

import jakarta.persistence.*;

import java.time.Instant;

/** One recorded redirect: when it happened and what the client sent. */
@Entity
@Table(name = "click_events")
public class ClickEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "link_id", nullable = false)
    private ShortLink link;

    @Column(nullable = false)
    private Instant clickedAt;

    @Column(length = 512)
    private String referrer;

    @Column(length = 512)
    private String userAgent;

    protected ClickEvent() {}

    public ClickEvent(ShortLink link, Instant clickedAt, String referrer, String userAgent) {
        this.link = link;
        this.clickedAt = clickedAt;
        this.referrer = truncate(referrer);
        this.userAgent = truncate(userAgent);
    }

    private static String truncate(String value) {
        if (value == null || value.isBlank()) return null;
        return value.length() > 512 ? value.substring(0, 512) : value;
    }

    public Long getId() { return id; }
    public ShortLink getLink() { return link; }
    public Instant getClickedAt() { return clickedAt; }
    public String getReferrer() { return referrer; }
    public String getUserAgent() { return userAgent; }
}
