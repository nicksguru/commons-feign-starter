# HttpStatusRetrieverVisitor

`guru.nicks.commons.feign.decoder.HttpStatusRetrieverVisitor` — module `commons-feign-starter`.

Reflection visitor that pulls an `HttpStatus` out of the exception types it knows: `BusinessException` (via a custom
mapper), `FeignException` (via its status code), and `ResponseStatusException` (via its status). Used internally when
building the "local" exception of a parsed remote call, and reusable anywhere you need to classify an exception chain
by HTTP status.

## Overview

- Extends `ReflectionVisitor<HttpStatus>`; the three `visit(...)` methods annotated with `ReflectionVisitorMethod` are
  dispatched against the most specific matching type of the visited exception.
- Constructor takes `Function<BusinessException, HttpStatus>` — your project's way of deriving a status from business
  exceptions.
- `visit(FeignException)`: status `-1` (request not sent, e.g. `IOException`) is normalized to
  `504 GATEWAY_TIMEOUT`; the result is resolved via `HttpRequestUtils.resolveHttpStatus(int)`.
- `visit(ResponseStatusException)`: uses `getStatusCode().value()` and resolves it to an `HttpStatus` (defensively
  tolerating `null`).
- Each `visit` returns `Optional<HttpStatus>` — empty when the visitor cannot contribute, letting the reflection
  visitor continue with the next exception in the chain.

## Quick Start

```java
import guru.nicks.commons.feign.decoder.HttpStatusRetrieverVisitor;

import org.springframework.http.HttpStatus;

import java.util.function.Function;

// business exceptions in your project know their own status
Function<BusinessException, HttpStatus> mapper = e -> e.getHttpStatus();

HttpStatusRetrieverVisitor visitor = new HttpStatusRetrieverVisitor(mapper);
```

## Examples

### Direct application to a single exception

`apply(...)` processes exactly one exception (the visitor machinery walks chains itself when fed by its driver):

```java
import guru.nicks.commons.feign.decoder.HttpStatusRetrieverVisitor;

import org.springframework.http.HttpStatus;

import feign.FeignException;

import java.util.Optional;

HttpStatusRetrieverVisitor visitor = /* injected or constructed */ null;

Optional<HttpStatus> status = visitor.apply(feignException);
// -> e.g. Optional[NOT_FOUND] for a 404 response
// -> Optional[GATEWAY_TIMEOUT] when feignException.status() == -1
```

### FeignException normalization

A `FeignException` created by `FeignException.errorExecuting(...)` (request failed before a response arrived) carries
status `-1`; this visitor reports it as `504 GATEWAY_TIMEOUT` so callers can treat it as an upstream availability
problem:

```java
import guru.nicks.commons.feign.decoder.HttpStatusRetrieverVisitor;

import org.springframework.http.HttpStatus;

import feign.FeignException;

HttpStatusRetrieverVisitor visitor = /* ... */;

HttpStatus status = visitor.apply(FeignException.errorExecuting("connect failed", request, new java.io.IOException()))
        .orElse(HttpStatus.INTERNAL_SERVER_ERROR);
// -> GATEWAY_TIMEOUT
```

## Notes

- `HttpStatus.resolve(int)` may yield `null` for unknown codes; `Optional.ofNullable` + `map` in the
  `ResponseStatusException` branch handles that by returning an empty `Optional`.
- The `BusinessException` branch delegates fully to the injected mapper — if the mapper returns `null`, the result is
  an empty `Optional` (not an exception).
- This class does not walk chains by itself; combine it with the reflection-visitor driver (as
  `FailedRemoteCallParserVisitor` does) to traverse causes.

## See Also

- [FailedRemoteCallParserVisitor](FailedRemoteCallParserVisitor.md) — consumes this visitor for local exceptions
- [FeignErrorDecoder](FeignErrorDecoder.md) — performs the same `-1` → 504 normalization while decoding
- [FeignExceptionParser](FeignExceptionParser.md) — chain-parsing entry point
- [Module README](../../../../../../README.md)
