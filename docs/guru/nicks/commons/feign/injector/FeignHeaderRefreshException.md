# FeignHeaderRefreshException

`guru.nicks.commons.feign.injector.FeignHeaderRefreshException` — module `commons-feign-starter`.

Runtime exception thrown by `ExpirableFeignHeaderInjector` when all attempts to obtain a fresh header value have
failed, no usable cached value remains, and the failure policy is `FAIL_FAST`. If you see it, the auth provider is (or
was) unreachable for longer than the retry + stale + negative-cache windows.

## Overview

- Extends `RuntimeException` — Feign interceptor failures surface as unchecked exceptions at request time.
- Constructor takes the header name and the last refresh failure (`@Nullable Throwable cause`), and builds a fixed
  message: `Unable to obtain '<headerName>' header: all refresh attempts failed and no usable cached value remains`.
- The `cause` carries the last underlying error (e.g. the final `RestClientException` after all Resilience4j retries),
  or `null` if unknown.
- Only thrown under `FailurePolicy.FAIL_FAST` (the default); with `FailurePolicy.SEND_EMPTY` the injector returns an
  empty value instead and no exception occurs.

## Quick Start

You normally catch it around Feign calls guarded by an expiring-token injector:

```java
import guru.nicks.commons.feign.injector.FeignHeaderRefreshException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class FeignExceptionHandler {

    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    @ExceptionHandler(FeignHeaderRefreshException.class)
    public void onHeaderRefreshFailure() {
        // auth provider down: report 503 instead of a stack trace
    }
}
```

## Examples

### Where it comes from

Inside `ExpirableFeignHeaderInjector.serveLastKnownGoodOrFail()`: after the negative-cache window, outside the stale
window, with `getFailurePolicy() == FailurePolicy.FAIL_FAST`:

```java
import guru.nicks.commons.cache.AsyncCacheRefresher;
import guru.nicks.commons.feign.injector.FeignHeaderRefreshException;

import guru.nicks.commons.feign.injector.ExpirableFeignHeaderInjector;

ExpirableFeignHeaderInjector injector = /* your subclass bean */ null;

try {
    String headerValue = injector.getHeaderValue();
} catch (FeignHeaderRefreshException e) {
    Throwable lastRefreshFailure = e.getCause();   // e.g. RestClientException from the token endpoint
}
```

### Choosing SEND_EMPTY instead

If a missing header is preferable to a failing request, override the failure policy in your injector subclass:

```java
import guru.nicks.commons.cache.AsyncCacheRefresher;
import guru.nicks.commons.feign.injector.ExpirableFeignHeaderInjector;

import java.time.Duration;

public class TolerantInjector extends ExpirableFeignHeaderInjector {

    @Override
    public AsyncCacheRefresher.FailurePolicy getFailurePolicy() {
        return AsyncCacheRefresher.FailurePolicy.SEND_EMPTY;   // no FeignHeaderRefreshException, empty header value
    }
}
```

## Notes

- The exception message deliberately does not include the cause text — inspect `getCause()` for the underlying failure.
- The name passed to the constructor is the configured header name (e.g. `Authorization`), not the token type.
- This class has no special accessors — everything is in the message and the cause chain.

## See Also

- [ExpirableFeignHeaderInjector](ExpirableFeignHeaderInjector.md) — the only place this exception is thrown
- [FeignHeaderInjector](FeignHeaderInjector.md) — the injection contract around it
- [Module README](../../../../../../README.md)
