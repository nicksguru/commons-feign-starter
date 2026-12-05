# OAuth2AuthorizationCodeInjector

`guru.nicks.commons.feign.injector.OAuth2AuthorizationCodeInjector` — module `commons-feign-starter`.

Abstract Feign header injector implementing the complete OAuth2 **Authorization Code flow**: it posts user credentials
to the authorization endpoint, extracts the authorization code (from the `Location` header or response body), exchanges
it for an access token at the token endpoint, and serves that token as a cached `Authorization` header until shortly
before it expires. Extend it (implementing `sendAlert`) when a remote API requires user-delegated tokens.

## Overview

- Extends `ExpirableFeignHeaderInjector` — inherits caching, preemptive async refresh, Resilience4j retries, negative
  caching, stale serving and failure policies. Only `sendAlert(Throwable)` remains abstract.
- Header name: `HttpHeaders.AUTHORIZATION`; value prefix: `Bearer ` (set by `ExpirableHeaderMapper`).
- Constructor arguments:
  - `String tokenUrl` — OAuth2 token endpoint.
  - `BasicAuthCredentials clientCredentials` — `username` = `client_id`, `password` = `client_secret` (optional).
  - `String scope` — optional (`@Nullable`).
  - `BasicAuthCredentials userCredentials` — end-user credentials for the authorization endpoint (username and
    password required).
  - `String authorizationUrl`, `String redirectUrl` — authorization endpoint and redirect URI (no actual redirect
    happens; the URI is just sent as a form parameter / expected in the response `Location` header).
  - `RestClient restClient` — used for both endpoints.
  - `ExpirableHeaderMapper expirableHeaderMapper` — converts the token response to `ExpirableHeader`.
- Protected getters: `getTokenUrl()`, `getAuthorizationUrl()`, `getRedirectUrl()`.
- The authorization code is extracted with the internal pattern `\bcode=([^&]+)` from either the redirect `Location`
  header or a direct response body.

## Quick Start

```java
import guru.nicks.commons.feign.injector.FeignHeaderInjector;
import guru.nicks.commons.feign.injector.OAuth2AuthorizationCodeInjector;

import guru.nicks.commons.auth.domain.BasicAuthCredentials;
import guru.nicks.commons.feign.mapper.ExpirableHeaderMapper;

import jakarta.annotation.Nullable;

import org.springframework.web.client.RestClient;

public class LegacyPortalInjector extends OAuth2AuthorizationCodeInjector {

    public LegacyPortalInjector(String tokenUrl,
            BasicAuthCredentials clientCredentials,
            @Nullable String scope,
            BasicAuthCredentials userCredentials,
            String authorizationUrl,
            String redirectUrl,
            RestClient restClient,
            ExpirableHeaderMapper expirableHeaderMapper) {
        super(tokenUrl, clientCredentials, scope, userCredentials,
                authorizationUrl, redirectUrl, restClient, expirableHeaderMapper);
    }

    @Override
    protected void sendAlert(@Nullable Throwable t) {
        // e.g. alertingService.send("Legacy portal token refresh failed", t)
    }
}
```

Register it as a `FeignHeaderInjector` bean in the target client's private configuration.

## Examples

### The two-phase token acquisition

`obtainFreshHeader()` runs the full flow:

1. `POST {authorizationUrl}` (form-encoded): `response_type=code`, `client_id`, `redirect_uri`, `username`,
   `password`, plus `scope` when configured. The code is read from `Location: ...?code=...` or from the body.
2. `POST {tokenUrl}` (form-encoded, with `Authorization: Basic <clientCredentials>` header):
   `grant_type=authorization_code`, `redirect_uri`, `code`, plus `scope` when configured. The `OAuth2AccessTokenDto`
   response is mapped to `ExpirableHeader` via `expirableHeaderMapper.toHeader(...)`.

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;
import guru.nicks.commons.feign.injector.OAuth2AuthorizationCodeInjector;

import java.time.Instant;

OAuth2AuthorizationCodeInjector injector = /* your subclass bean */ null;

// forces a fresh acquisition (normally you just call getHeaderValue())
ExpirableHeader header = injector.obtainFreshHeader();

header.getValue();          // raw access token
header.getValuePrefix();    // "Bearer "
header.getExpirationDate(); // issued + expiresInSeconds (null if the provider sent no expires_in)
```

### Client secret is optional, user password is not

Constructor validation (`ValiDsl`): `tokenUrl`, `clientCredentials.username`, `userCredentials.username`,
`userCredentials.password`, `authorizationUrl`, `redirectUrl` must be non-blank; the client secret (`password`) may be
missing, and `scope` may be `null`:

```java
import guru.nicks.commons.auth.domain.BasicAuthCredentials;

BasicAuthCredentials clientCredentials = new BasicAuthCredentials();
clientCredentials.setUsername("my-client-id");
// no client secret set - allowed

BasicAuthCredentials userCredentials = new BasicAuthCredentials();
userCredentials.setUsername("john.doe");
userCredentials.setPassword("s3cret");   // required - IllegalArgumentException otherwise
```

## Notes

- Client credentials are sent **only** to the token endpoint as a Basic Auth header; the authorization endpoint call
  never contains the client secret.
- Failures on either endpoint raise `RestClientException` (wrapped with the failing URL in the message) — these travel
  through the base class' retry/negative-cache machinery, eventually calling `sendAlert(...)`.
- The `RestClient` bean should be a Spring-managed one (message converters, timeouts configured globally).
- The mapper bean is auto-registered by `CommonsFeignAutoConfiguration` (via
  `Mappers.getMapper(ExpirableHeaderMapper.class)`), so you can inject `ExpirableHeaderMapper` into your subclass
  constructor.

## See Also

- [ExpirableFeignHeaderInjector](ExpirableFeignHeaderInjector.md) — caching/refresh/retry behavior inherited from here
- [OAuth2ClientCredentialsInjector](OAuth2ClientCredentialsInjector.md) — simpler flow for server-to-server auth
- [ExpirableHeaderMapper](../mapper/ExpirableHeaderMapper.md) — token response → header mapping
- [ExpirableHeader](../domain/ExpirableHeader.md) — the cached header value object
- [Module README](../../../../../../README.md)
- Cucumber tests:
  [OAuth2AuthorizationCodeInjector.feature](../../../../../../src/test/resources/cucumber/OAuth2AuthorizationCodeInjector.feature)
