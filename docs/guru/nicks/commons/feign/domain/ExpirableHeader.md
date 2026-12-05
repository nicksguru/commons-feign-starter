# ExpirableHeader

`guru.nicks.commons.feign.domain.ExpirableHeader` — module `commons-feign-starter`.

Immutable value object describing an HTTP header with a lifetime: a value, an optional value prefix (e.g. `Bearer `),
when it was issued, and when it expires. It is the cached currency of `ExpirableFeignHeaderInjector` — anything you
fetch that can be put into a Feign header and goes stale (JWT access tokens above all) is modeled as this class.

## Overview

- Lombok `@Value` (immutable) with `@Builder(toBuilder = true)`; the all-args constructor is `protected` so that
  subclasses outside this package are possible (used internally for negative-cache entries).
- Fields:
  - `String valuePrefix` — prepended to `value` when formatting the header, e.g. `AuthUtils.BEARER_AUTH_PREFIX`
    (`"Bearer "`); may be blank/absent.
  - `String value` — the header value itself, e.g. the raw access token.
  - `Instant issuedDate` — when the header was obtained.
  - `Instant expirationDate` — `null` means the header never expires.
- `ExpirableHeaderMapper.toHeader(...)` produces instances from `OAuth2AccessTokenDto`.

## Quick Start

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;

import java.time.Instant;

ExpirableHeader header = ExpirableHeader.builder()
        .valuePrefix("Bearer ")
        .value("eyJhbGciOi...")
        .issuedDate(Instant.now())
        .expirationDate(Instant.now().plusSeconds(300))
        .build();

String fullValue = header.getValuePrefix() + header.getValue();   // "Bearer eyJhbGciOi..."
```

## Examples

### Eternal header (no expiration)

Omitting `expirationDate` marks the header as never-expiring. Caching layers treat it accordingly — e.g.
`ExpirableFeignHeaderInjector` skips async refresh scheduling for eternal headers:

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;

import java.time.Instant;

ExpirableHeader eternal = ExpirableHeader.builder()
        .value("api-key-42")
        .issuedDate(Instant.now())
        .build();   // expirationDate == null

boolean neverExpires = eternal.getExpirationDate() == null;   // true
```

### Copy-on-write with toBuilder()

Because instances are immutable, "updating" a header means deriving a new one:

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;

import java.time.Instant;

ExpirableHeader renewed = header.toBuilder()
        .value("eyJhbGciOi...new")
        .issuedDate(Instant.now())
        .expirationDate(Instant.now().plusSeconds(300))
        .build();
```

## Notes

- `expirationDate == null` ("eternal header") is significant in several places: the stale-window logic of
  `ExpirableFeignHeaderInjector` refuses to serve an eternal last-known-good header stale, precisely because a stale
  deadline cannot be computed.
- The class is `@NonFinal` on purpose — the class comment names negative cache entries as the subclassing use case
  (that is how `ExpirableFeignHeaderInjector` marks failed refreshes without evicting cache entries).

## See Also

- [ExpirableFeignHeaderInjector](../injector/ExpirableFeignHeaderInjector.md) — caches and refreshes instances of this class
- [ExpirableHeaderMapper](../mapper/ExpirableHeaderMapper.md) — builds instances from OAuth2 token responses
- [FailedRemoteCall](FailedRemoteCall.md) — the other domain object of this package
- [Module README](../../../../../../README.md)
