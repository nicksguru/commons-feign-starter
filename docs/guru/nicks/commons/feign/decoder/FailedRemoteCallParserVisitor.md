# FailedRemoteCallParserVisitor

`guru.nicks.commons.feign.decoder.FailedRemoteCallParserVisitor` — module `commons-feign-starter`.

Stateful reflection visitor that dissects an exception chain into the three parts of `FailedRemoteCall`: the original
exception, a "local" exception (what the failure means for the caller), and a "remote" exception (reconstructed from
the remote service's JSON error body). You rarely use it directly — `FeignExceptionParser` drives it.

## Overview

- Extends `StatefulReflectionVisitor<State, FailedRemoteCall>`; each part of the result builder is initialized only
  once, no matter how many exceptions are visited along the chain.
- The `visit(Throwable, State)` method (annotated `ReflectionVisitorMethod`) stops chain traversal as soon as both
  local and remote exceptions are known, or the chain ends — and then **always** returns a non-empty `Optional` with a
  fully or partially populated `FailedRemoteCall` (possibly with all fields `null`).
- Local exception detection: a `BusinessException` passes as-is; `SocketException` (covers `ConnectException`, e.g.
  unknown host) becomes a `ServiceTimeoutException`; otherwise the HTTP status is retrieved via the injected
  `HttpStatusRetrieverVisitor` and mapped by the `httpStatusMapper` function.
- Remote exception detection: if the visited throwable is a `FeignException` whose `responseBody()` is non-empty JSON
  parseable into `BusinessExceptionDto`, it is converted by the injected `businessExceptionDtoMapper`.
- Nested class `State` holds the `FailedRemoteCall.FailedRemoteCallBuilder` while the chain is traversed.

## Quick Start

Usually instantiated via constructor injection and driven by `FeignExceptionParser`:

```java
import guru.nicks.commons.feign.decoder.FailedRemoteCallParserVisitor;
import guru.nicks.commons.feign.decoder.FeignExceptionParser;
import guru.nicks.commons.feign.decoder.HttpStatusRetrieverVisitor;

import com.fasterxml.jackson.databind.ObjectMapper;

var visitor = new FailedRemoteCallParserVisitor(
        businessExceptionDtoMapper,      // Function<BusinessExceptionDto, Optional<BusinessException>>
        httpStatusCodeMapper,            // BiFunction<HttpStatus, Throwable, BusinessException>
        new HttpStatusRetrieverVisitor(businessExceptionMapper),
        objectMapper);                   // com.fasterxml.jackson.databind.ObjectMapper

FeignExceptionParser parser = new FeignExceptionParser(visitor);
```

## Examples

### Walking an exception chain

The visitor is stateless per parse: `createNewState()` gives it a fresh builder for every run (done by
`FeignExceptionParser.parse(...)`):

```java
import guru.nicks.commons.feign.decoder.FailedRemoteCallParserVisitor;
import guru.nicks.commons.feign.decoder.FailedRemoteCallParserVisitor.State;
import guru.nicks.commons.feign.domain.FailedRemoteCall;

import java.util.Optional;

FailedRemoteCallParserVisitor visitor = /* injected */ null;
State state = visitor.createNewState();

// direct use: visit() consumes the current throwable of the chain
Optional<FailedRemoteCall> result = visitor.visit(causeChainHead, state);
// -> non-empty once both parts are found or the chain ended
```

### What each pass contributes

For a 404 from a microservice returning `BusinessExceptionDto` JSON:

- 1st pass (the `FeignException`): `originalException` set; remote body parsed → `remoteException` = the mapped
  `BusinessException`; `FeignException` status → `localException` (e.g. `NotFoundException`) via status mapper.
- Traversal stops immediately because both are known.

For a connection failure (`ConnectException`):

- `originalException` set; `localException` = `new ServiceTimeoutException(t)` (from the `SocketException` branch);
- `remoteException` stays `null` — nothing to parse.

## Notes

- Constructor arguments are `@NonNull` (Lombok runtime checks): the DTO mapper must tolerate `null` arguments, per its
  contract.
- The visitor never throws on unparsable bodies — JSON parse failures are traced at `TRACE` level and simply leave
  `remoteException` unset.
- Response bytes are only parsed when non-empty; the raw body is logged at `TRACE` level before parsing.

## See Also

- [FeignExceptionParser](FeignExceptionParser.md) — the public entry point driving this visitor
- [FailedRemoteCall](../domain/FailedRemoteCall.md) — the produced result and its `getDeepCause()`
- [HttpStatusRetrieverVisitor](HttpStatusRetrieverVisitor.md) — status extraction used for local exceptions
- [Module README](../../../../../../README.md)
