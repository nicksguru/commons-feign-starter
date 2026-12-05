# FeignExceptionParser

`guru.nicks.commons.feign.decoder.FeignExceptionParser` — module `commons-feign-starter`.

One-method facade over `FailedRemoteCallParserVisitor` that walks an exception chain and reconstructs what actually
happened on a failed Feign call — including the remote service's business exception, if its JSON error body could be
parsed. Use it in catch blocks to rethrow the most meaningful exception instead of a raw `FeignException`.

## Overview

- `parse(Throwable)` iterates the chain (subclass exceptions before superclasses, via
  `SubclassBeforeSuperclassExceptionIterator`) and feeds each throwable to the injected visitor until it reports
  completion.
- Always returns a non-null `FailedRemoteCall` — fully or partially populated, possibly with all fields `null`.
- `checkNotNull` guards the input: passing `null` throws immediately.
- Typical companion is `FailedRemoteCall.getDeepCause()`, which yields remote → local → original exception in that
  order.

## Quick Start

```java
import guru.nicks.commons.feign.decoder.FeignExceptionParser;
import guru.nicks.commons.feign.domain.FailedRemoteCall;

import guru.nicks.commons.exception.BusinessException;

// feignExceptionParser is a Spring bean wired with FailedRemoteCallParserVisitor
try {
    feignClient.someMethod();
} catch (Exception e) {
    throw feignExceptionParser.parse(e).getDeepCause();
}
```

## Examples

### Inspecting the parse result

When you need more than just the cause — e.g. to distinguish "own microservice said user not found" from "HTTP 404 in
general":

```java
import guru.nicks.commons.feign.decoder.FeignExceptionParser;
import guru.nicks.commons.feign.domain.FailedRemoteCall;

import guru.nicks.commons.exception.BusinessException;
import guru.nicks.commons.exception.user.UserNotFoundException;

import feign.FeignException;

FailedRemoteCall call = feignExceptionParser.parse(e);

call.getOriginalException();   // the exception Feign threw, e.g. FeignException
call.getLocalException();      // what the status means locally, e.g. NotFoundException (nullable)
call.getRemoteException();     // rebuilt from JSON body, e.g. UserNotFoundException (nullable)
call.getDeepCause();           // remote, else local, else original
```

### Rethrowing for upstream handling

Because `getDeepCause()` prefers the remote exception, exceptions from your own microservices (which return
`BusinessExceptionDto` JSON) propagate as if they had been thrown locally; foreign services degrade to plain
`BadRequestException`-style exceptions based on HTTP status:

```java
import guru.nicks.commons.feign.decoder.FeignExceptionParser;

import guru.nicks.commons.exception.BusinessException;

import org.springframework.stereotype.Service;

@Service
public class OrderFacade {

    private final FeignExceptionParser feignExceptionParser;

    public OrderFacade(FeignExceptionParser feignExceptionParser) {
        this.feignExceptionParser = feignExceptionParser;
    }

    public void placeOrder() {
        try {
            orderClient.createOrder(/* ... */);
        } catch (Exception e) {
            throw feignExceptionParser.parse(e).getDeepCause();
        }
    }
}
```

## Notes

- The iterator order (`SubclassBeforeSuperclassExceptionIterator`) matters: more specific exception types are examined
  first, so a wrapped `FeignException` is parsed before its generic `RuntimeException` wrapper.
- The method never returns `null`; if the visitor contract were broken, an `IllegalStateException` would be thrown
  instead.
- The visitor always produces a (possibly all-`null`-field) result, hence the `orElseThrow` after `acceptUntilResult`
  is a guard, not an expected failure path.

## See Also

- [FailedRemoteCallParserVisitor](FailedRemoteCallParserVisitor.md) — the engine behind `parse(...)`
- [FailedRemoteCall](../domain/FailedRemoteCall.md) — the result type and `getDeepCause()` semantics
- [FeignErrorDecoder](FeignErrorDecoder.md) — how statuses become exceptions in the first place
- [Module README](../../../../../../README.md)
- Cucumber tests:
  [FeignExceptionParser.feature](../../../../../../src/test/resources/cucumber/FeignExceptionParser.feature)
