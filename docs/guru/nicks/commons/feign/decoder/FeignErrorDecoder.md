# FeignErrorDecoder

`guru.nicks.commons.feign.decoder.FeignErrorDecoder` — module `commons-feign-starter`.

Feign `ErrorDecoder` that maps HTTP error statuses to your `BusinessException` hierarchy and wraps retryable errors
(5xx on non-POST methods) in `RetryableException` so Feign retries them. Register it as a bean and Feign uses it
automatically for every failing response.

## Overview

- Constructor takes a `BiFunction<Integer, Throwable, BusinessException>` HTTP-status-to-exception mapper; the original
  `FeignException` (from Feign's `Default` decoder) is passed as the second argument and ends up in `getCause()`.
- Status normalization before mapping:
  - `-1` (request never sent because of an `IOException`) → `504 GATEWAY_TIMEOUT`;
  - remote `500 INTERNAL_SERVER_ERROR` → `502 BAD_GATEWAY` (to distinguish remote errors from local ones).
- Retry policy: only 5xx statuses are retryable, and only for idempotent methods — `POST` is never retried (may create
  multiple entities). Retryable results have the shape
  `RetryableException(status, message, httpMethod, BusinessException, 0L, request)`; non-retryable ones return the
  `BusinessException` directly.
- `RetryableException`s coming from Feign's `Default` decoder are propagated as-is, keeping retries working.

## Quick Start

```java
import guru.nicks.commons.feign.decoder.FeignErrorDecoder;

import feign.codec.ErrorDecoder;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OrderClientConfig {

    @Bean
    public ErrorDecoder errorDecoder() {
        // e.g. 404 -> NotFoundException, 403 -> ForbiddenException (your own mapping)
        return new FeignErrorDecoder((httpStatusCode, cause) -> myStatusMapper.apply(httpStatusCode, cause));
    }
}
```

## Examples

### Catching decoded business exceptions

After installation, a 404 from the remote service surfaces as your mapped exception, with the original `FeignException`
as cause:

```java
import guru.nicks.commons.feign.domain.FailedRemoteCall;
import guru.nicks.commons.feign.decoder.FeignExceptionParser;

import guru.nicks.commons.exception.BusinessException;
import guru.nicks.commons.exception.http.NotFoundException;

import feign.FeignException;

try {
    orderClient.findOrder(orderId);
} catch (NotFoundException e) {
    // mapped from HTTP 404 by the decoder; FeignException is the cause
    Throwable original = e.getCause();
} catch (BusinessException e) {
    // any other mapped status
}
```

### Retryable vs non-retryable outcomes

For a `502` on `GET`, `decode(...)` returns
`RetryableException(BusinessException(FeignException))` — Feign (with the starter's `FeignRetryer`) retries it. The
same status on `POST` returns the bare `BusinessException` — no retry, because `POST` is not idempotent:

```java
import guru.nicks.commons.feign.decoder.FeignErrorDecoder;

import feign.Request;
import feign.Response;
import feign.RetryableException;

import feign.codec.ErrorDecoder;

ErrorDecoder decoder = new FeignErrorDecoder(statusMapper);

Response response = /* a 5xx response to a GET request */;
Exception result = decoder.decode("OrderClient#findOrder(String)", response);

if (result instanceof RetryableException retryable) {
    // Feign will retry; retryable.getCause() is the BusinessException
}
```

### Where the retry decision lives

`requestIsRetryable(...)` resolves the response status via `HttpRequestUtils.resolveHttpStatus(int)` and requires:

- the status to be a 5xx server error, **and**
- the request method to differ from `Request.HttpMethod.POST`.

Everything else (4xx client errors, POST requests) returns the mapped `BusinessException` as-is.

## Notes

- The status passed to the mapper is the *normalized* one (504 for `-1`, 502 for remote 500), while the
  `RetryableException` (when produced) is created with the **original** `response.status()`.
- A 400 response wraps into `BadRequestException(FeignException)` per the class contract — the retryable variant would
  be `RetryableException(BadRequestException(FeignException))`, but 400 is never retryable by policy.
- If no bean of this class exists, Feign falls back to its `Default` decoder, which only produces `FeignException`s.

## See Also

- [FeignRetryer](../FeignRetryer.md) — executes the retries for `RetryableException`s
- [FeignExceptionParser](FeignExceptionParser.md) — post-mortem chain analysis when you catch the exception
- [FailedRemoteCall](../domain/FailedRemoteCall.md) — structured view of original/local/remote exceptions
- [CommonsFeignAutoConfiguration](../config/CommonsFeignAutoConfiguration.md) — global Feign bean setup
- [Module README](../../../../../../README.md)
