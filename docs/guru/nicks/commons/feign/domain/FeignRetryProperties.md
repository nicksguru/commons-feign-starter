# FeignRetryProperties

`guru.nicks.commons.feign.domain.FeignRetryProperties` — module `commons-feign-starter`.

Immutable, validated `@ConfigurationProperties` bean holding the Feign retry policy: initial delay between attempts,
maximum delay, and maximum number of attempts. You normally never touch the class itself — set the properties, and
`CommonsFeignAutoConfiguration` builds a `FeignRetryer` from them.

## Overview

- Prefix: `spring.cloud.openfeign.retry` (declared via `@ConfigurationProperties`).
- Registered by `CommonsFeignAutoConfiguration` through `@EnableConfigurationProperties(FeignRetryProperties.class)`.
- Validation (`@Validated` + Jakarta constraints): both durations are `@NotNull`; `maxAttempts` is `@NotNull` and
  `@Min(0)`.
- Lombok `@Value` (immutable) with `@NonFinal` — a subclass is required so Spring/CGLIB can bind the values; builder
  included (`toBuilder = true`) for tests.
- The auto-configuration additionally checks both delays with `positiveOrZero()` when creating the `Retryer` bean.

## Quick Start

```yaml
spring:
  cloud:
    openfeign:
      retry:
        initial-delay-between-attempts: 100ms
        max-delay-between-attempts: 1s
        max-attempts: 3
```

Relaxed binding accepts the camelCase field names as-is (`initialDelayBetweenAttempts`,
`maxDelayBetweenAttempts`, `maxAttempts`) as well as kebab-case.

## Examples

### Reading the properties programmatically

The bound bean is injectable like any other configuration properties bean:

```java
import guru.nicks.commons.feign.domain.FeignRetryProperties;

import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RetryReporter {

    private final FeignRetryProperties properties;

    public RetryReporter(FeignRetryProperties properties) {
        this.properties = properties;
    }

    public Duration initialDelay() {
        return properties.getInitialDelayBetweenAttempts();
    }

    public int maxAttempts() {
        return properties.getMaxAttempts();
    }
}
```

### Custom retryer built from the properties

`CommonsFeignAutoConfiguration` does exactly this (with extra validation):

```java
import guru.nicks.commons.feign.FeignRetryer;
import guru.nicks.commons.feign.domain.FeignRetryProperties;

import feign.Retryer;

FeignRetryProperties properties = /* injected */ null;

Retryer retryer = new FeignRetryer(
        properties.getInitialDelayBetweenAttempts().abs().toMillis(),
        properties.getMaxDelayBetweenAttempts().abs().toMillis(),
        properties.getMaxAttempts());
```

## Notes

- There are no defaults for any property — all three must be present or startup validation fails
  (`@NotNull`/`@Min(0)` on an unbound property triggers binding errors).
- `maxAttempts = 0` is a valid configuration and means "no retries" (consistent with `@Min(0)`).
- The `@NonFinal` annotation is not about mutability in practice: CGLIB subclasses the class to bind property values
  (nested classes wouldn't need it).

## See Also

- [FeignRetryer](../FeignRetryer.md) — the retryer built from these properties
- [CommonsFeignAutoConfiguration](../config/CommonsFeignAutoConfiguration.md) — where binding is enabled
- [Module README](../../../../../../README.md)
