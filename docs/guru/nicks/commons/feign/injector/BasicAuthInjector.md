# BasicAuthInjector

`guru.nicks.commons.feign.injector.BasicAuthInjector` — module `commons-feign-starter`.

Feign request interceptor that puts a precomputed HTTP Basic Auth header into every outgoing request. Use it when a
Feign client talks to an endpoint protected with username/password Basic Auth.

## Overview

- Implements `FeignHeaderInjector`; the header name is `HttpHeaders.AUTHORIZATION` (`"Authorization"`).
- The header value is computed **once** in the constructor via `BasicAuthCredentials.convertToHeaderValue()` (the
  `Basic ` prefix plus Base64-encoded `username:password`), then served unchanged on every request.
- `getHeaderValue()` is exposed via a Lombok getter — it returns the same immutable value all the time.
- The parent interface's `apply(RequestTemplate)` skips the header when the value is blank (not the case here, but the
  contract is inherited).

## Quick Start

```java
import guru.nicks.commons.feign.injector.BasicAuthInjector;
import guru.nicks.commons.feign.injector.FeignHeaderInjector;

import guru.nicks.commons.auth.domain.BasicAuthCredentials;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class WarehouseClientConfig {

    @Bean
    public FeignHeaderInjector basicAuthInjector(BasicAuthCredentials warehouseCredentials) {
        return new BasicAuthInjector(warehouseCredentials);
    }
}
```

Wire it to a client via its private configuration:

```java
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(name = "warehouse-service", url = "${warehouse-service.url}",
        configuration = WarehouseClientConfig.class)
public interface WarehouseClient {

    String fetchStock(String sku);
}
```

## Examples

### Constructing from credentials

`BasicAuthCredentials` carries `username` / `password`; the injector encodes them immediately:

```java
import guru.nicks.commons.feign.injector.BasicAuthInjector;
import guru.nicks.commons.feign.injector.FeignHeaderInjector;

import guru.nicks.commons.auth.domain.BasicAuthCredentials;

import org.springframework.http.HttpHeaders;

BasicAuthCredentials credentials = /* loaded from config, e.g. @ConfigurationProperties */ null;

FeignHeaderInjector injector = new BasicAuthInjector(credentials);

injector.getHeaderName();     // -> "Authorization"
injector.getHeaderValue();    // -> "Basic dXNlcjpwYXNz..." (computed once)
```

### Outgoing request

Every request made through the client the injector is attached to carries the header:

```
POST /stock HTTP/1.1
Authorization: Basic dXNlcjpwYXNz...
```

## Notes

- The Base64 encoding happens once at construction time — if the underlying credentials are rotated at runtime, create
  a new injector (or use `ExpirableFeignHeaderInjector` for refreshable tokens).
- The header value is never blank here (unless the credentials themselves render blank), so the parent's blank-value
  skip logic effectively never triggers.
- Private Feign configuration classes must not be annotated `@Configuration` — otherwise they apply globally.

## See Also

- [FeignHeaderInjector](FeignHeaderInjector.md) — the interface contract (name + value, blank-value skip)
- [ExpirableFeignHeaderInjector](ExpirableFeignHeaderInjector.md) — for expiring tokens instead of static credentials
- [Module README](../../../../../../README.md)
- Cucumber tests:
  [BasicAuthInjector.feature](../../../../../../src/test/resources/cucumber/BasicAuthInjector.feature)
