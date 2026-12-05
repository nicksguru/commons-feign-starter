# ExpirableHeaderMapper

`guru.nicks.commons.feign.mapper.ExpirableHeaderMapper` — module `commons-feign-starter`.

MapStruct mapper converting an OAuth2 token response (`OAuth2AccessTokenDto`) into a cacheable `ExpirableHeader` with
the `Bearer ` prefix and an absolute expiration instant. It is the glue between the OAuth2 injectors and the token
endpoint's response format.

## Overview

- Interface annotated `@Mapper(config = DefaultMapStructConfig.class)` — uses the project-wide MapStruct defaults.
- `toHeader(OAuth2AccessTokenDto dto)` produces an `ExpirableHeader`:
  - `valuePrefix` = constant `AuthUtils.BEARER_AUTH_PREFIX` (`"Bearer "`);
  - `value` = `dto.accessToken()`;
  - `issuedDate` = `Instant.now()`;
  - `expirationDate` = `Instant.now().plusSeconds(expiresInSeconds)`, or `null` when `expiresInSeconds` is `null`.
- The expiration calculation lives in `calculateHeaderExpirationDate(Long)`, registered under the MapStruct qualifier
  `@Named("calculateHeaderExpirationDate")`.
- A singleton instance is registered as a bean by `CommonsFeignAutoConfiguration` via
  `Mappers.getMapper(ExpirableHeaderMapper.class)`, so you can inject it.

## Quick Start

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;
import guru.nicks.commons.feign.mapper.ExpirableHeaderMapper;
import guru.nicks.commons.rest.dto.OAuth2AccessTokenDto;

import org.springframework.stereotype.Service;

@Service
public class TokenService {

    private final ExpirableHeaderMapper mapper;

    public TokenService(ExpirableHeaderMapper mapper) {
        this.mapper = mapper;
    }

    public ExpirableHeader wrap(OAuth2AccessTokenDto accessTokenDto) {
        return mapper.toHeader(accessTokenDto);
    }
}
```

Or without Spring, via the MapStruct factory:

```java
import guru.nicks.commons.feign.mapper.ExpirableHeaderMapper;

import org.mapstruct.factory.Mappers;

ExpirableHeaderMapper mapper = Mappers.getMapper(ExpirableHeaderMapper.class);
```

## Examples

### Mapping a token response

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;
import guru.nicks.commons.feign.mapper.ExpirableHeaderMapper;
import guru.nicks.commons.rest.dto.OAuth2AccessTokenDto;

import org.mapstruct.factory.Mappers;

import java.time.Instant;

OAuth2AccessTokenDto dto = new OAuth2AccessTokenDto(
        "Bearer",           // tokenType
        3600L,              // expiresInSeconds
        "eyJhbGciOi...");   // accessToken

ExpirableHeader header = Mappers.getMapper(ExpirableHeaderMapper.class).toHeader(dto);

header.getValuePrefix();    // -> "Bearer "
header.getValue();          // -> "eyJhbGciOi..."
header.getIssuedDate();     // -> now
header.getExpirationDate(); // -> now + 3600s
```

### Missing expires_in

When the auth provider does not return an expiry, the header becomes "eternal" (`expirationDate == null`) — the
caching injector then skips async refresh scheduling for it:

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;
import guru.nicks.commons.feign.mapper.ExpirableHeaderMapper;
import guru.nicks.commons.rest.dto.OAuth2AccessTokenDto;

import org.mapstruct.factory.Mappers;

OAuth2AccessTokenDto noExpiry = new OAuth2AccessTokenDto("Bearer", null, "token-42");
ExpirableHeader header = Mappers.getMapper(ExpirableHeaderMapper.class).toHeader(noExpiry);

header.getExpirationDate();   // -> null (means: never expires)
```

## Notes

- `calculateHeaderExpirationDate(Long)` takes the *seconds-until-expiry* value (not an epoch timestamp) and anchors it
  at `Instant.now()` at mapping time — clock skew between services shifts the effective lifetime accordingly (this is
  one reason the async refresh runs at 80% of the TTL, not at the last second).
- The `issuedDate` is also stamped at mapping time, not at token issuance on the provider side.

## See Also

- [ExpirableHeader](../domain/ExpirableHeader.md) — the produced value object
- [CommonsFeignAutoConfiguration](../config/CommonsFeignAutoConfiguration.md) — registers the mapper bean
- [OAuth2ClientCredentialsInjector](../injector/OAuth2ClientCredentialsInjector.md),
  [OAuth2AuthorizationCodeInjector](../injector/OAuth2AuthorizationCodeInjector.md) — main consumers
- [Module README](../../../../../../README.md)
