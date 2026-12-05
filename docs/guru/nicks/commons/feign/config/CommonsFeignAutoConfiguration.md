# CommonsFeignAutoConfiguration

`guru.nicks.commons.feign.config.CommonsFeignAutoConfiguration` — module `commons-feign-starter`.

Spring Boot auto-configuration that applies common Feign customizations to **all** Feign clients: full log level, a
sort/pageable-aware encoder, a logging retryer, and the header mapper bean. Add the module to your dependencies and the
beans appear — no imports or `@EnableFeignClients` changes needed beyond what Spring Cloud OpenFeign already requires.

## Overview

- Registered in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`, so it is picked up
  by Spring Boot automatically.
- Beans registered (each behind `@ConditionalOnMissingBean`, so your own bean of the same type wins):
  - `Logger.Level` — `Logger.Level.FULL` (the `feign.client.config.default.loggerLevel` setting had stopped working for
    enabling logging).
  - `Encoder` — `BugfixSortPageableEncoder` wrapping a `SpringEncoder`, fixing `sort=id,DESC` serialization for
    `Pageable`/`Sort` arguments (the encoder from `FeignClientsConfiguration` does not support Spring Data Web
    parameters).
  - `Retryer` — `FeignRetryer` built from `FeignRetryProperties` (replaces the default `Retryer.NEVER_RETRY`).
  - `ExpirableHeaderMapper` — MapStruct mapper, obtained via `Mappers.getMapper(...)`.
- Enables `FeignRetryProperties` binding under the `spring.cloud.openfeign.retry` prefix; delay properties are
  validated to be zero or positive when the `Retryer` bean is created.
- Per-client extras (e.g. a `RequestInterceptor`) should go into private configs referenced via
  `FeignClient#configuration()` — such classes must **not** be annotated `@Configuration`.

## Quick Start

Declare a Feign client and call it — the starter's beans apply automatically:

```java
import org.springframework.cloud.openfeign.FeignClient;

import java.util.List;

@FeignClient(name = "order-service", url = "${order-service.url}")
public interface OrderClient {

    List<String> findOrders();
}
```

```java
// in any Spring bean
import java.util.List;

List<String> orders = orderClient.findOrders();
```

## Examples

### Application properties

Retry policy (bound to `FeignRetryProperties`):

```yaml
spring:
  cloud:
    openfeign:
      retry:
        initial-delay-between-attempts: 500ms
        max-delay-between-attempts: 5s
        max-attempts: 3
```

All three properties are mandatory (`@NotNull`; `max-attempts` also `@Min(0)`), so failing to set them fails startup
validation.

### Overriding a starter bean

Every registered bean is guarded by `@ConditionalOnMissingBean` — define your own to replace it:

```java
import feign.Logger;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class MyFeignConfig {

    @Bean
    public Logger.Level feignLoggerLevel() {
        return Logger.Level.BASIC;   // wins over the starter's FULL
    }
}
```

### Per-client interceptor (private configuration)

Install a header injector for one client only — note the missing `@Configuration` annotation, per the Spring Cloud
OpenFeign contract:

```java
import guru.nicks.commons.feign.injector.FeignHeaderInjector;

import org.springframework.http.HttpHeaders;

public class OrderClientAuthConfig {

    @Bean
    public FeignHeaderInjector apiKeyInjector() {
        // any FeignHeaderInjector implementation, e.g. BasicAuthInjector
        return request -> request.header(HttpHeaders.AUTHORIZATION, "Bearer ...");
    }
}
```

```java
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(name = "order-service", url = "${order-service.url}",
        configuration = OrderClientAuthConfig.class)
public interface OrderClient {
    // methods
}
```

## Notes

- The `Encoder` bean injects `ObjectProvider<FeignHttpMessageConverters>` and `DataWebProperties` — the latter provides
  the actual `page` / `size` / `sort` parameter names, honoring your `spring.data.web.*` settings.
- The `Retryer` bean applies `.abs()` to both delays before constructing `FeignRetryer`, so negative configured values
  would only pass if they also pass the `positiveOrZero()` validation (they don't) — belt and suspenders.
- `feign.client.config.default.loggerLevel` combined with the starter's `Logger.Level` bean: Feign logging output
  itself is governed by `FeignLogger` if you register it as a bean; `Level.NONE` always disables logging.

## See Also

- [FeignRetryProperties](../domain/FeignRetryProperties.md) — retry property names and defaults
- [FeignRetryer](../FeignRetryer.md), [BugfixSortPageableEncoder](../BugfixSortPageableEncoder.md),
  [FeignLogger](../FeignLogger.md) — the wired implementations
- [ExpirableHeaderMapper](../mapper/ExpirableHeaderMapper.md) — the registered mapper bean
- [FeignHeaderInjector](../injector/FeignHeaderInjector.md) — how to inject auth headers per client
- [Module README](../../../../../../README.md)
