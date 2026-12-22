package com.eln.shortener.repository;

import com.eln.shortener.model.ClickEvent;
import com.eln.shortener.model.ShortLink;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {

    long countByLink(ShortLink link);

    long countByLinkAndClickedAtGreaterThanEqual(ShortLink link, Instant since);

    List<ClickEvent> findByLinkAndClickedAtGreaterThanEqualOrderByClickedAtAsc(ShortLink link, Instant since);

    /** Rows of [referrer (nullable), click count], most clicks first. */
    @Query("""
            select c.referrer, count(c) from ClickEvent c
            where c.link = :link
            group by c.referrer
            order by count(c) desc
            """)
    List<Object[]> topReferrers(@Param("link") ShortLink link, Pageable pageable);

    void deleteByLink(ShortLink link);
}
