# FeignRetryer

`guru.nicks.commons.feign.FeignRetryer` — module `commons-feign-starter`.

Feign `Retryer` based on `Retryer.Default` (exponential backoff, factor 1.5) that additionally logs every retry at
`ERROR` level. Reach for it to get Feign retries with visibility into how many attempts were made and why.

## Overview

- Constructor mirrors `Retryer.Default`: initial period in ms, maximum period in ms, maximum number of attempts.
- `continueOrPropagate(RetryableException)` logs the upcoming sleep interval and attempt counter before delegating to
  the parent logic, which decides whether to retry or propagate.
- Overrides `clone()` to return a fresh `FeignRetryer` — Feign clones the retryer per request, and the parent's
  `clone()` would create a plain `Retryer.Default`, losing logging (and resetting attempts correctly).
- Backoff schedule (same as parent): `period * 1.5^(attempt - 1)`, capped at `maxPeriod`.
- Registered out of the box by `CommonsFeignAutoConfiguration`, with values bound from the
  `spring.cloud.openfeign.retry.*` properties (see `FeignRetryProperties`).

## Quick Start

```java
import guru.nicks.commons.feign.FeignRetryer;

import feign.Retryer;

// first retry after 100ms, never later than 1s apart, 3 attempts total
Retryer retryer = new FeignRetryer(100L, 1000L, 3);
```

Via application properties (the starter wires this automatically):

```yaml
spring:
  cloud:
    openfeign:
      retry:
        initial-delay-between-attempts: 100ms
        max-delay-between-attempts: 1s
        max-attempts: 3
```

## Examples

### Retry schedule and log output

With `new FeignRetryer(100L, 400L, 4)`, a failing non-POST request produces:

```
attempt 1: request fails -> sleep 100 ms -> attempt 2/4
attempt 2: request fails -> sleep 150 ms -> attempt 3/4
attempt 3: request fails -> sleep 225 ms -> attempt 4/4
attempt 4: request fails -> RetryableException propagates to the caller
```

Each retry logs one line like:

```
ERROR Sleeping 150 ms. before attempt 3/4 failed because of: [502 Bad Gateway] during [GET] to [http://x/y]
```

### When requests are retried at all

The retryer only sees `RetryableException` — the starter's `FeignErrorDecoder` produces it for 5xx responses of
idempotent (non-POST) methods, and Feign itself retries on `IOException` (connection failures). POST requests are never
retried (see `FeignErrorDecoder`).

```java
import guru.nicks.commons.feign.FeignRetryer;

import feign.Retryer;

// bean in the global Feign configuration
@Bean
public Retryer feignRetryer() {
    return new FeignRetryer(500L, 5000L, 5);
}
```

## Notes

- Attempt numbering starts at 1; the log line shows the *next* attempt (`currentAttempt + 1`) and is only emitted while
  retries remain (`currentAttempt < maxAttempts`).
- `nextMaxInterval()` replicates the parent's (inaccessible) interval computation purely for logging; it does not affect
  business logic.
- `clone()` is deliberately overridden (allowed here) because `feign.SynchronousMethodHandler` clones the retryer on
  every request; the parent `Default.clone()` would drop the logging behavior.
- Delays are non-negative by contract of the auto-configuration (`positiveOrZero()` check on the bound properties).

## See Also

- [FeignRetryProperties](domain/FeignRetryProperties.md) — the bound retry properties
- [CommonsFeignAutoConfiguration](config/CommonsFeignAutoConfiguration.md) — registers this retryer for all clients
- [FeignErrorDecoder](decoder/FeignErrorDecoder.md) — decides which statuses become retryable
- [Module README](../../../../../README.md)
- Cucumber tests: [FeignRetryer.feature](../../../../../src/test/resources/cucumber/FeignRetryer.feature)
