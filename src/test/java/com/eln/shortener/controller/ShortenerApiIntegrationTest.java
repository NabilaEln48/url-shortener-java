package com.eln.shortener.controller;

import com.eln.shortener.model.ShortLink;
import com.eln.shortener.repository.ShortLinkRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ShortenerApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ShortLinkRepository links;

    private long createLink(String alias, String longUrl) throws Exception {
        MvcResult result = mvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"" + longUrl + "\",\"alias\":\"" + alias
                                + "\",\"title\":\"Integration " + alias + "\",\"tags\":[\"it\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(alias))
                .andExpect(jsonPath("$.shortPath").value("/" + alias))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @Test
    void createRedirectThenStatsFlow() throws Exception {
        long id = createLink("it-flow", "https://example.com/landing");

        mvc.perform(get("/it-flow")
                        .header("Referer", "https://news.example/article")
                        .header("User-Agent", "IntegrationTest/1.0"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/landing"));

        mvc.perform(get("/api/links/" + id + "/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(1))
                .andExpect(jsonPath("$.clicksToday").value(1))
                .andExpect(jsonPath("$.clicksLast7Days").value(1))
                .andExpect(jsonPath("$.clicksByDay", hasSize(7)))
                .andExpect(jsonPath("$.topReferrers[0].referrer").value("https://news.example/article"));

        mvc.perform(get("/api/links/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clickCount").value(1));
    }

    @Test
    void generatedCodeWhenAliasOmitted() throws Exception {
        mvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"https://example.com/generated\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code", matchesPattern("[A-Za-z0-9]{7}")));
    }

    @Test
    void duplicateAliasReturns409AndBadInputReturns400() throws Exception {
        createLink("it-dupe", "https://example.com/one");

        mvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"https://example.com/two\",\"alias\":\"it-dupe\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"ftp://example.com/file\",\"alias\":\"it-ftp\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"https://example.com\",\"alias\":\"bad alias!\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownCode404DisabledAndExpired410() throws Exception {
        mvc.perform(get("/it-missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        long id = createLink("it-toggle", "https://example.com/toggle");
        mvc.perform(post("/api/links/" + id + "/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.status").value("DISABLED"));
        mvc.perform(get("/it-toggle")).andExpect(status().isGone());

        mvc.perform(post("/api/links/" + id + "/toggle"))
                .andExpect(jsonPath("$.enabled").value(true));
        mvc.perform(get("/it-toggle")).andExpect(status().isFound());

        ShortLink link = links.findByCode("it-toggle").orElseThrow();
        link.setExpiresAt(Instant.now().minusSeconds(60));
        links.save(link);
        mvc.perform(get("/it-toggle")).andExpect(status().isGone());
        mvc.perform(get("/api/links/code/it-toggle"))
                .andExpect(jsonPath("$.status").value("EXPIRED"));
    }

    @Test
    void searchUpdateAndDelete() throws Exception {
        long id = createLink("it-search", "https://example.com/searchable");

        mvc.perform(get("/api/links").param("q", "searchable").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", hasItem("it-search")));

        mvc.perform(put("/api/links/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Renamed\",\"tags\":[\"docs\",\"java\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed"))
                .andExpect(jsonPath("$.tags", contains("docs", "java")));

        mvc.perform(delete("/api/links/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/links/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/it-search")).andExpect(status().isNotFound());
    }

    @Test
    void globalStatsAndSeededLinks() throws Exception {
        mvc.perform(get("/api/links/code/spring"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.longUrl").value("https://spring.io"));

        mvc.perform(get("/api/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLinks", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.activeLinks", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.topLinks", not(empty())));
    }
}
