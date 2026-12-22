package com.eln.shortener.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "short_links")
public class ShortLink {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Short code or custom alias; unique across all links. */
    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 2048)
    private String longUrl;

    private String title;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "link_tags", joinColumns = @JoinColumn(name = "link_id"))
    @Column(name = "tag")
    private List<String> tags = new ArrayList<>();

    @Column(nullable = false)
    private boolean enabled = true;

    private Instant expiresAt;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant updatedAt;

    @Column(nullable = false)
    private long clickCount;

    protected ShortLink() {}

    public ShortLink(String code, String longUrl, String title, List<String> tags,
                     Instant expiresAt, Instant createdAt) {
        this.code = code;
        this.longUrl = longUrl;
        this.title = title;
        setTags(tags);
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    public LinkStatus statusAt(Instant now) {
        if (!enabled) return LinkStatus.DISABLED;
        if (isExpired(now)) return LinkStatus.EXPIRED;
        return LinkStatus.ACTIVE;
    }

    public void recordClick() {
        clickCount++;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getLongUrl() { return longUrl; }
    public void setLongUrl(String longUrl) { this.longUrl = longUrl; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) {
        this.tags = tags == null ? new ArrayList<>() : new ArrayList<>(tags);
    }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public long getClickCount() { return clickCount; }
    public void setClickCount(long clickCount) { this.clickCount = clickCount; }
}
