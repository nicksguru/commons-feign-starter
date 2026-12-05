# FeignHeaderInjector

`guru.nicks.commons.feign.injector.FeignHeaderInjector` — module `commons-feign-starter`.

Feign `RequestInterceptor` specialization for injecting a single static-per-call request header: implementations
provide `getHeaderName()` and `getHeaderValue()`, and every outgoing Feign request receives that header. Use it as the
common contract for auth injectors (`BasicAuthInjector`, the OAuth2 injectors) or quick one-off header additions.

## Overview

- Extends `feign.RequestInterceptor`; the default `apply(RequestTemplate)` sets the header returned by
  `getHeaderName()` to the value returned by `getHeaderValue()`.
- Blank header values are skipped — no empty header is ever sent (checked with `StringUtils.isNotBlank`).
- Implementations decide when (and whether) the value is stable: computed once in the constructor
  (`BasicAuthInjector`) or refreshed per call (`ExpirableFeignHeaderInjector`).
- Only two methods to implement — the minimal possible interceptor surface for header-based auth.

## Quick Start

Inline implementation for a simple API-key header:

```java
import guru.nicks.commons.feign.injector.FeignHeaderInjector;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ReportClientConfig {

    @Bean
    public FeignHeaderInjector apiKeyInjector() {
        return new FeignHeaderInjector() {
            @Override
            public String getHeaderName() {
                return "X-Api-Key";
            }

            @Override
            public String getHeaderValue() {
                return "secret-42";
            }
        };
    }
}
```

## Examples

### Wiring into a Feign client

Attach the bean via the client's private configuration (no `@Configuration` annotation on that class!):

```java
import guru.nicks.commons.feign.injector.FeignHeaderInjector;

import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(name = "report-service", url = "${report-service.url}",
        configuration = ReportClientConfig.class)
public interface ReportClient {

    String buildReport(String period);
}
```

Every request then carries `X-Api-Key: secret-42`.

### Blank values send nothing

The default `apply(...)` is defensive: if `getHeaderValue()` returns blank (e.g. an auth provider is down and the
failure policy is `SEND_EMPTY`), the request simply goes out without the header:

```java
import guru.nicks.commons.feign.injector.FeignHeaderInjector;

import feign.RequestTemplate;

import org.apache.commons.lang3.StringUtils;

public class MaybeHeaderInjector implements FeignHeaderInjector {

    @Override
    public String getHeaderName() {
        return "X-Trace-Id";
    }

    @Override
    public String getHeaderValue() {
        return StringUtils.EMPTY;   // blank -> apply() skips the header entirely
    }
}
```

## Notes

- The header is set via `request.header(name, value)` — a repeated name replaces the previous value rather than
  appending duplicates.
- Prefer `BasicAuthInjector` or the OAuth2 subclasses over hand-rolling Authorization headers; this interface is the
  contract they share.
- Private Feign configuration classes referenced from `@FeignClient(configuration = ...)` must not be annotated
  `@Configuration`, otherwise the beans apply to all clients.

## See Also

- [BasicAuthInjector](BasicAuthInjector.md) — ready-made Basic Auth implementation
- [ExpirableFeignHeaderInjector](ExpirableFeignHeaderInjector.md) — caching/refreshing base for expiring tokens
- [OAuth2ClientCredentialsInjector](OAuth2ClientCredentialsInjector.md),
  [OAuth2AuthorizationCodeInjector](OAuth2AuthorizationCodeInjector.md) — OAuth2 flows on this contract
- [Module README](../../../../../../README.md)
- Cucumber tests:
  [FeignHeaderInjector.feature](../../../../../../src/test/resources/cucumber/FeignHeaderInjector.feature)
