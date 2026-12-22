package com.eln.shortener.repository;

import com.eln.shortener.model.ShortLink;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ShortLinkRepository extends JpaRepository<ShortLink, Long> {

    Optional<ShortLink> findByCode(String code);

    boolean existsByCode(String code);

    /**
     * Search by code / long URL / title. The status filter arrives pre-translated
     * from the service: {@code enabled} plus at most one of {@code expiresBefore}
     * (expired links) or {@code notExpiredAt} (still-active links).
     */
    @Query("""
            select l from ShortLink l
            where (:q is null or lower(l.code) like :q
                   or lower(l.longUrl) like :q
                   or lower(coalesce(l.title, '')) like :q)
              and (:enabled is null or l.enabled = :enabled)
              and (:expiresBefore is null or (l.expiresAt is not null and l.expiresAt <= :expiresBefore))
              and (:notExpiredAt is null or l.expiresAt is null or l.expiresAt > :notExpiredAt)
            """)
    Page<ShortLink> search(@Param("q") String q,
                           @Param("enabled") Boolean enabled,
                           @Param("expiresBefore") Instant expiresBefore,
                           @Param("notExpiredAt") Instant notExpiredAt,
                           Pageable pageable);

    long countByEnabledFalse();

    long countByEnabledTrueAndExpiresAtLessThanEqual(Instant now);

    @Query("select count(l) from ShortLink l where l.enabled = true and (l.expiresAt is null or l.expiresAt > :now)")
    long countActive(@Param("now") Instant now);

    @Query("select coalesce(sum(l.clickCount), 0) from ShortLink l")
    long sumClickCount();

    List<ShortLink> findTop5ByOrderByClickCountDescCreatedAtAsc();
}
