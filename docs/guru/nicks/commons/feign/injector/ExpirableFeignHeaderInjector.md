# ExpirableFeignHeaderInjector

`guru.nicks.commons.feign.injector.ExpirableFeignHeaderInjector` — module `commons-feign-starter`.

Abstract Feign header injector that caches an expiring header (typically an OAuth2 access token wrapped in
`ExpirableHeader`) in a single-entry Caffeine cache, refreshes it asynchronously before it expires, retries failed
refreshes, and degrades gracefully (stale values, negative caching) when the auth provider is down. Extend it whenever
a Feign client needs a token that expires.

## Overview

- Implements `FeignHeaderInjector` (header injection) and `AsyncCacheRefresher<ExpirableHeader>` (lifecycle/refresh
  contract, from `commons-utils`).
- `getHeaderValue()` serves the cached header until `ExpirableHeader.getExpirationDate()`; values are formatted as
  `valuePrefix + value` (prefix skipped when blank).
- **Preemptive refresh:** after each successful load, `possiblyScheduleAsyncRefresh(...)` schedules a single background
  refresh at `calculateAsyncRefreshDate(...)` — by default `80%` of the TTL (`getAsyncRefreshTtlPercent()`), on a
  single-threaded `ScheduledExecutorService` (exposed via `getCacheRefresherTask()`).
- **Retries:** `obtainFreshHeader()` runs wrapped in a Resilience4j `Retry` (created by
  `Resilience4jUtils.createDefaultRetrier(...)`); each retry is logged at `ERROR` level, the final failure is passed to
  the abstract `sendAlert(Throwable)`.
- **Negative caching:** when all refresh attempts fail, a special `FailedHeader` entry is cached for
  `getFailureCacheTtl()` (default 10 s), so failing auth providers are not hammered on every request.
- **Stale serving:** during the stale window (`getStaleWindow()`, default 60 s past the expiration date), the last
  known good header is served while one background refresh is scheduled (no refresh storm thanks to an in-flight
  flag).
- **Failure policy:** when no usable value remains — `FailurePolicy.FAIL_FAST` (default) throws
  `FeignHeaderRefreshException`; `FailurePolicy.SEND_EMPTY` returns an empty header value (which the parent interface
  then skips injecting).
- `@PreDestroy shutdown()` stops the refresher executor (5 s graceful, then forced).

## Quick Start

Extend and implement the two abstract methods:

```java
import guru.nicks.commons.feign.domain.ExpirableHeader;
import guru.nicks.commons.feign.injector.ExpirableFeignHeaderInjector;

import jakarta.annotation.Nullable;

import java.time.Instant;

import org.springframework.stereotype.Component;

@Component
public class StaticTokenInjector extends ExpirableFeignHeaderInjector {

    @Override
    protected ExpirableHeader obtainFreshHeader() {
        // fetch a fresh header value, e.g. POST to the auth provider's token endpoint
        return ExpirableHeader.builder()
                .valuePrefix("Bearer ")
                .value("eyJhbGciOi...")
                .issuedDate(Instant.now())
                .expirationDate(Instant.now().plusSeconds(300))
                .build();
    }

    @Override
    protected void sendAlert(@Nullable Throwable t) {
        // integrate your alerting, e.g. alertingService.send(...)
    }
}
```

For OAuth2 token endpoints, prefer the ready-made abstract subclasses
[OAuth2ClientCredentialsInjector](OAuth2ClientCredentialsInjector.md) /
[OAuth2AuthorizationCodeInjector](OAuth2AuthorizationCodeInjector.md) — they only leave `sendAlert(...)` to you.

## Examples

### Subclass with custom tuning

All knobs have defaults and are overridable:

```java
import guru.nicks.commons.cache.AsyncCacheRefresher;
import guru.nicks.commons.feign.domain.ExpirableHeader;
import guru.nicks.commons.feign.injector.ExpirableFeignHeaderInjector;

import jakarta.annotation.Nullable;

import java.time.Duration;

public class PatientTokenInjector extends ExpirableFeignHeaderInjector {

    @Override
    protected ExpirableHeader obtainFreshHeader() {
        return /* fetch token */ null;
    }

    @Override
    protected void sendAlert(@Nullable Throwable t) {
        /* page the on-call engineer */
    }

    @Override
    public Duration getFailureCacheTtl() {
        return Duration.ofSeconds(30);   // wait longer between refresh attempts when the provider is down
    }

    @Override
    public AsyncCacheRefresher.FailurePolicy getFailurePolicy() {
        return AsyncCacheRefresher.FailurePolicy.SEND_EMPTY;   // don't fail requests, just omit the header
    }
}
```

### Behind a Feign client

Register the subclass as a bean in the client's private configuration — the inherited `apply(RequestTemplate)` injects
`Authorization: <prefix><value>` into every request:

```java
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(name = "billing-service", url = "${billing-service.url}",
        configuration = BillingClientConfig.class)
public interface BillingClient {

    String charge(String orderId);
}
```

```java
import guru.nicks.commons.feign.injector.FeignHeaderInjector;

import org.springframework.context.annotation.Bean;

public class BillingClientConfig {

    @Bean
    public FeignHeaderInjector tokenInjector() {
        return new PatientTokenInjector();
    }
}
```

### Refresh timeline

For a token valid 10 minutes (issued at `t0`):

1. `t0` — first call triggers `loadToCache(...)`: `obtainFreshHeader()` runs (with Resilience4j retries), the header is
   cached and `lastKnownGoodHeader` is updated.
2. `t0 + 8min` (80% of TTL) — scheduled async refresh fires, a new header replaces the cached one.
3. If step 2 fails repeatedly — negative cache for 10 s, then the next request retries; within
   expiration + 60 s the stale header is still served; past that, `FeignHeaderRefreshException` (FAIL_FAST) or an empty
   value (SEND_EMPTY).

## Notes

- The Caffeine cache has `maximumSize(1)` and a single key; it is built by
  `CaffeineEntryExpirationCondition.createCaffeineBuilder(ExpirableHeader::getExpirationDate)`, so entries vanish at
  their expiration date.
- Eternal headers (`expirationDate == null`) skip async refresh scheduling, and are never served stale — the stale
  deadline can't be computed, and serving them forever would mask a permanent refresh failure.
- Null loads would make Caffeine retry on every request, hence the `FailedHeader` negative-cache entry instead of
  `null`.
- The Resilience4j event publisher is wired lazily on the first `loadToCache(...)` call (the class has no constructor
  of its own to do it in).
- `sendAlert(...)` is called on final refresh failure but failures are not re-thrown to the caller of
  `getHeaderValue()` unless the fail-fast policy kicks in with no usable value left.

## See Also

- [ExpirableHeader](../domain/ExpirableHeader.md) — the cached payload
- [FeignHeaderInjector](FeignHeaderInjector.md) — the header-injection contract this class extends
- [FeignHeaderRefreshException](FeignHeaderRefreshException.md) — thrown under the FAIL_FAST policy
- [OAuth2ClientCredentialsInjector](OAuth2ClientCredentialsInjector.md),
  [OAuth2AuthorizationCodeInjector](OAuth2AuthorizationCodeInjector.md) — ready-made abstract subclasses for OAuth2
- [Module README](../../../../../../README.md)
- Cucumber tests:
  [ExpirableFeignHeaderInjector.feature](../../../../../../src/test/resources/cucumber/ExpirableFeignHeaderInjector.feature)
