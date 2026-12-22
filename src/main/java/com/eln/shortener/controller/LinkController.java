package com.eln.shortener.controller;

import com.eln.shortener.dto.LinkDtos.CreateLinkRequest;
import com.eln.shortener.dto.LinkDtos.LinkResponse;
import com.eln.shortener.dto.LinkDtos.PageResponse;
import com.eln.shortener.dto.LinkDtos.UpdateLinkRequest;
import com.eln.shortener.dto.StatsDtos.LinkStatsResponse;
import com.eln.shortener.model.LinkStatus;
import com.eln.shortener.service.ShortLinkService;
import com.eln.shortener.service.StatsService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;

@RestController
@RequestMapping("/api/links")
public class LinkController {

    private final ShortLinkService service;
    private final StatsService stats;
    private final Clock clock;

    public LinkController(ShortLinkService service, StatsService stats, Clock clock) {
        this.service = service;
        this.stats = stats;
        this.clock = clock;
    }

    @PostMapping
    public ResponseEntity<LinkResponse> create(@Valid @RequestBody CreateLinkRequest req) {
        LinkResponse body = LinkResponse.from(service.create(req), now());
        return ResponseEntity.created(URI.create("/api/links/" + body.id())).body(body);
    }

    @GetMapping
    public PageResponse<LinkResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) LinkStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Pageable capped = PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), 100), pageable.getSort());
        return PageResponse.from(service.list(q, status, capped).map(l -> LinkResponse.from(l, now())));
    }

    @GetMapping("/{id}")
    public LinkResponse getById(@PathVariable Long id) {
        return LinkResponse.from(service.getById(id), now());
    }

    @GetMapping("/code/{code}")
    public LinkResponse getByCode(@PathVariable String code) {
        return LinkResponse.from(service.getByCode(code), now());
    }

    @PutMapping("/{id}")
    public LinkResponse update(@PathVariable Long id, @Valid @RequestBody UpdateLinkRequest req) {
        return LinkResponse.from(service.update(id, req), now());
    }

    @PostMapping("/{id}/toggle")
    public LinkResponse toggle(@PathVariable Long id) {
        return LinkResponse.from(service.toggle(id), now());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/stats")
    public LinkStatsResponse stats(@PathVariable Long id) {
        return stats.linkStats(id);
    }

    private Instant now() {
        return Instant.now(clock);
    }
}
