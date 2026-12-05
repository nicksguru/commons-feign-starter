# OAuth2ClientCredentialsInjector

`guru.nicks.commons.feign.injector.OAuth2ClientCredentialsInjector` — module `commons-feign-starter`.

Abstract Feign header injector implementing the OAuth2 **Client Credentials flow**: it posts `client_id` /
`client_secret` to the token endpoint, caches the access token as a `Bearer Authorization` header until shortly before
it expires, and refreshes it in the background. The standard choice for server-to-server Feign calls where no user is
involved.

## Overview

- Extends `ExpirableFeignHeaderInjector` — inherits Caffeine caching, preemptive async refresh (80% of TTL by default),
  Resilience4j retries with logging, negative caching, stale serving, and the FAIL_FAST / SEND_EMPTY failure policies.
  Only `sendAlert(Throwable)` remains abstract.
- Header name: `HttpHeaders.AUTHORIZATION`; the value prefix `Bearer ` comes from `ExpirableHeaderMapper`.
- Constructor arguments:
  - `String tokenUrl` — OAuth2 token endpoint.
  - `BasicAuthCredentials clientCredentials` — `username` = `client_id` (required), `password` = `client_secret`
    (optional).
  - `String scope` — optional (`@Nullable`).
  - `RestClient restClient` — used to call the token endpoint.
  - `ExpirableHeaderMapper expirableHeaderMapper` — maps the `OAuth2AccessTokenDto` response to `ExpirableHeader`.
- Protected getter: `getTokenUrl()`.
- Token request: `POST {tokenUrl}`, form-encoded `grant_type=client_credentials` plus `scope` when configured, with a
  precomputed `Authorization: Basic ...` header and `Content-Type: application/x-www-form-urlencoded`.

## Quick Start

```java
import guru.nicks.commons.feign.injector.OAuth2ClientCredentialsInjector;

import guru.nicks.commons.auth.domain.BasicAuthCredentials;
import guru.nicks.commons.feign.mapper.ExpirableHeaderMapper;

import jakarta.annotation.Nullable;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class PaymentServiceTokenInjector extends OAuth2ClientCredentialsInjector {

    public PaymentServiceTokenInjector(RestClient restClient,
            ExpirableHeaderMapper expirableHeaderMapper) {
        super(
                "https://auth.example.com/oauth2/token",
                clientCredentials(),        // BasicAuthCredentials bean (client_id [+ client_secret])
                null,                       // scope, optional
                restClient,
                expirableHeaderMapper);
    }

    @Override
    protected void sendAlert(@Nullable Throwable t) {
        // e.g. alertingService.send("Payment service token refresh failed", t)
    }

    private static BasicAuthCredentials clientCredentials() {
        var credentials = new BasicAuthCredentials();
        credentials.setUsername("payment-service-client");
        credentials.setPassword("top-secret");
        return credentials;
    }
}
```

## Examples

### Token acquisition and usage

`obtainFreshHeader()` (called by the base class, or directly to force a refresh) performs the single token request:

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;
import guru.nicks.commons.feign.injector.OAuth2ClientCredentialsInjector;

OAuth2ClientCredentialsInjector injector = /* your subclass bean */ null;

ExpirableHeader header = injector.obtainFreshHeader();

header.getValuePrefix();    // "Bearer "
header.getValue();          // raw access token from OAuth2AccessTokenDto.accessToken()
header.getExpirationDate(); // now + expiresInSeconds (null when the provider omits expires_in)
```

On the Feign side, every request through a client configured with this injector then carries:

```
Authorization: Bearer eyJhbGciOi...
```

### Constructor validation

Required non-blank values: `tokenUrl` and `clientCredentials.username` (the client secret may be absent, `scope` may be
`null`); `restClient` and `expirableHeaderMapper` must be non-null — violations throw `IllegalArgumentException` at
construction time:

```java
import guru.nicks.commons.auth.domain.BasicAuthCredentials;

BasicAuthCredentials credentials = new BasicAuthCredentials();
credentials.setUsername("public-client");   // client secret optional

OAuth2ClientCredentialsInjector injector = /* new YourInjector(tokenUrl, credentials, scope, restClient, mapper) */ null;
injector.getTokenUrl();   // protected getter, e.g. for logging
```

## Notes

- Non-2xx token responses raise `RestClientException` (message includes the token URL and status) — handled by the
  base class' retry/negative-cache/stale logic, not by this class.
- Tokens are refreshed asynchronously at 80% of their lifetime by default; an explicit `getHeaderValue()` only hits the
  token endpoint when the cached token has actually expired.
- The `RestClient` should come from Spring's context so timeouts and converters are consistent with the rest of your
  application.

## See Also

- [ExpirableFeignHeaderInjector](ExpirableFeignHeaderInjector.md) — inherited caching/refresh behavior
- [OAuth2AuthorizationCodeInjector](OAuth2AuthorizationCodeInjector.md) — when user credentials are involved
- [ExpirableHeaderMapper](../mapper/ExpirableHeaderMapper.md) — the token-to-header mapping
- [ExpirableHeader](../domain/ExpirableHeader.md) — the cached value object
- [Module README](../../../../../../README.md)
- Cucumber tests:
  [OAuth2ClientCredentialsInjector.feature](../../../../../../src/test/resources/cucumber/OAuth2ClientCredentialsInjector.feature)
