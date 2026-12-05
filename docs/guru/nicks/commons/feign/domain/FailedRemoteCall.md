# FailedRemoteCall

`guru.nicks.commons.feign.domain.FailedRemoteCall` — module `commons-feign-starter`.

Structured, immutable summary of a failed remote (Feign) call: the original exception, what the failure means locally,
and the remote business exception reconstructed from the response body. Produced by `FeignExceptionParser`; use
`getDeepCause()` to pick the most meaningful exception to rethrow.

## Overview

- Lombok `@Value` with `@Builder(toBuilder = true)`; the builder class exposes getters so the parser can fill fields
  incrementally.
- Fields:
  - `Throwable originalException` — the exception that was parsed (never set to `null` by the parser).
  - `BusinessException localException` — caller-side view of the failure derived from the HTTP status, e.g.
    `ForbiddenException` or `NotFoundException`; can be `null`.
  - `BusinessException remoteException` — exception rebuilt when the remote party returned JSON parseable into
    `BusinessExceptionDto`, e.g. a `UserNotFoundException` subclass for 404; can be `null`.
- `getDeepCause()` infers the effective exception, skipping nulls, in order: remote → local → original. The idea is to
  report exceptions from your own microservices as if they were local ones.

## Quick Start

```java
import guru.nicks.commons.feign.decoder.FeignExceptionParser;
import guru.nicks.commons.feign.domain.FailedRemoteCall;

// in a catch block
FailedRemoteCall failed = feignExceptionParser.parse(e);
throw failed.getDeepCause();   // remote, else local, else original exception
```

## Examples

### Reading the three layers

For a 404 response whose JSON body encodes "user not found":

```java
import guru.nicks.commons.feign.domain.FailedRemoteCall;

import guru.nicks.commons.exception.http.NotFoundException;
import guru.nicks.commons.exception.user.UserNotFoundException;

import feign.FeignException;
import feign.RetryableException;

FailedRemoteCall failed = /* from feignExceptionParser.parse(e) */ null;

// retryable (non-POST) call:
failed.getOriginalException();   // RetryableException
failed.getLocalException();      // NotFoundException
failed.getRemoteException();     // UserNotFoundException

// non-retryable (POST) call:
failed.getOriginalException();   // NotFoundException
failed.getLocalException();      // NotFoundException
failed.getRemoteException();     // UserNotFoundException
```

In both cases the remote body was examined and, because it looked like a `BusinessExceptionDto`,
`remoteException` was populated.

### Manual construction

The class is also directly constructible, e.g. in tests:

```java
import guru.nicks.commons.feign.domain.FailedRemoteCall;

import guru.nicks.commons.exception.http.BadRequestException;

import feign.FeignException;

FailedRemoteCall failed = FailedRemoteCall.builder()
        .originalException(feignException)
        .localException(new BadRequestException(feignException))
        .build();

failed.getDeepCause();   // -> the BadRequestException (remote is null)
```

## Notes

- `getDeepCause()` returns `Throwable` (not `BusinessException`): when neither local nor remote exceptions were
  determined, the raw `originalException` (typically a `FeignException`) is returned.
- A result with all three fields `null` is theoretically possible (the parser contract allows partially populated
  results); in practice `originalException` is always set first by the parser visitor.
- Remote exceptions are only reconstructed if the response body is a JSON that can be mapped to `BusinessExceptionDto`
  — foreign services' HTML error pages leave `remoteException` unset.

## See Also

- [FeignExceptionParser](../decoder/FeignExceptionParser.md) — how instances are produced
- [FailedRemoteCallParserVisitor](../decoder/FailedRemoteCallParserVisitor.md) — the per-chain filling logic
- [ExpirableHeader](ExpirableHeader.md) — the other domain class of this package
- [Module README](../../../../../../README.md)
