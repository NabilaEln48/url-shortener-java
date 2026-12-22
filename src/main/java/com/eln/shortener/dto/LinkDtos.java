package com.eln.shortener.dto;

import com.eln.shortener.model.LinkStatus;
import com.eln.shortener.model.ShortLink;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;

public final class LinkDtos {

    private LinkDtos() {}

    public record CreateLinkRequest(
            @NotBlank @Size(max = 2048) String longUrl,
            @Pattern(regexp = "^[A-Za-z0-9_-]{3,32}$",
                    message = "alias must be 3-32 characters of letters, digits, dash or underscore")
            String alias,
            @Size(max = 200) String title,
            List<@Size(max = 50) String> tags,
            Instant expiresAt) {}

    /** PUT semantics: title/tags/expiresAt replace the stored values (null clears);
     *  enabled only changes when non-null. */
    public record UpdateLinkRequest(
            @Size(max = 200) String title,
            List<@Size(max = 50) String> tags,
            Instant expiresAt,
            Boolean enabled) {}

    public record LinkResponse(
            Long id,
            String code,
            String shortPath,
            String longUrl,
            String title,
            List<String> tags,
            boolean enabled,
            LinkStatus status,
            Instant expiresAt,
            Instant createdAt,
            Instant updatedAt,
            long clickCount) {

        public static LinkResponse from(ShortLink link, Instant now) {
            return new LinkResponse(link.getId(), link.getCode(), "/" + link.getCode(),
                    link.getLongUrl(), link.getTitle(), List.copyOf(link.getTags()),
                    link.isEnabled(), link.statusAt(now), link.getExpiresAt(),
                    link.getCreatedAt(), link.getUpdatedAt(), link.getClickCount());
        }
    }

    public record PageResponse<T>(List<T> content, int page, int size,
                                  long totalElements, int totalPages) {
        public static <T> PageResponse<T> from(Page<T> page) {
            return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }
}
