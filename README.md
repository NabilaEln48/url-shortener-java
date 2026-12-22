# URL Shortener (Java)

[![CI](https://github.com/NabilaEln48/url-shortener-java/actions/workflows/ci.yml/badge.svg)](https://github.com/NabilaEln48/url-shortener-java/actions/workflows/ci.yml)

A URL shortener REST API: create short links with generated Base62 codes or
custom aliases, redirect with click tracking, and read per-link and global
stats. Built with Java 21 and Spring Boot 3.4.1.

## Features

- **Create links** — long URL must be `http`/`https` with a host. Pick a custom
  alias (3–32 chars of letters, digits, dash, underscore; unique, reserved words
  like `api` rejected) or get a generated 7-character Base62 code, retried on
  collision. Optional title, tags, and expiry date/time (must be in the future).
- **Redirect** — `GET /{code}` answers `302` to the long URL and records a click
  event (timestamp, referrer, user-agent) while incrementing the click count.
  Unknown codes return `404`; expired or disabled links return `410 Gone` and
  record no click.
- **Manage links** — list with search over code / URL / title, an
  `ACTIVE` / `EXPIRED` / `DISABLED` status filter, and pagination; get by id or
  code; update title, tags, expiry, and enabled flag; toggle enable/disable;
  delete (click history goes with it). Link status is derived from the enabled
  flag and expiry, never stored.
- **Stats** — per link: total clicks, clicks today and in the last 7 days, a
  zero-filled clicks-by-day series for the last 7 days (UTC), and top
  referrers. Globally: total / active / expired / disabled link counts, total
  clicks, and the top 5 links by clicks.
- Validation on every request, DTO records, and a global exception handler
  returning 400 / 404 / 409 / 410 with a consistent error body. A few example
  links (`/spring`, `/java-docs`, `/eln-github`) are seeded on first start.

## Architecture

```
controller/   REST endpoints: link management, public redirect, global stats
service/      business rules (alias/code claiming, expiry, click recording, stats)
repository/   Spring Data JPA repositories, search and aggregation queries
model/        JPA entities: ShortLink, ClickEvent; derived LinkStatus
dto/          request/response records
exception/    NotFound / Conflict / Gone exceptions + global handler
config/       clock bean, seed data initializer
```

Requests flow controller → service → repository. Services are transactional,
so a redirect that records a click event and increments the counter either
fully succeeds or rolls back. The default profile uses an in-memory H2
database; the `postgres` profile (used by Docker Compose) uses PostgreSQL.

## Run it

With Maven (H2, no setup needed):

```bash
mvn spring-boot:run
```

With Docker Compose (app + PostgreSQL 16):

```bash
docker compose up --build
```

The API listens on `http://localhost:8080`.

Run the tests:

```bash
mvn test
```

## API

| Method | Path | Description |
| --- | --- | --- |
| GET | `/{code}` | Redirect (302) to the long URL; 404 unknown, 410 expired/disabled |
| POST | `/api/links` | Create a link (`longUrl`, optional `alias`, `title`, `tags`, `expiresAt`) |
| GET | `/api/links?q=&status=&page=&size=` | Search links (paginated; status `ACTIVE`/`EXPIRED`/`DISABLED`) |
| GET | `/api/links/{id}` | Get a link by id |
| GET | `/api/links/code/{code}` | Get a link by code/alias |
| PUT | `/api/links/{id}` | Replace title/tags/expiry; set `enabled` when provided |
| POST | `/api/links/{id}/toggle` | Enable/disable a link |
| DELETE | `/api/links/{id}` | Delete a link and its click history |
| GET | `/api/links/{id}/stats` | Per-link clicks, by-day series, top referrers |
| GET | `/api/stats` | Global totals and top links |

## Examples

```bash
# Create a link with a custom alias (omit "alias" for a generated code)
curl -X POST http://localhost:8080/api/links \
  -H "Content-Type: application/json" \
  -d '{"longUrl":"https://example.com/some/long/page","alias":"example","title":"Example","tags":["demo"]}'

# Follow it (302 to the long URL, click recorded)
curl -i http://localhost:8080/example

# Create a link that expires
curl -X POST http://localhost:8080/api/links \
  -H "Content-Type: application/json" \
  -d '{"longUrl":"https://example.com/promo","alias":"promo","expiresAt":"2027-01-31T23:59:59Z"}'

# Search active links, then check stats
curl "http://localhost:8080/api/links?q=example&status=ACTIVE"
curl http://localhost:8080/api/links/1/stats
curl http://localhost:8080/api/stats

# Disable a link (redirects then return 410), re-enable with the same call
curl -X POST http://localhost:8080/api/links/1/toggle
```

Made by ELN
