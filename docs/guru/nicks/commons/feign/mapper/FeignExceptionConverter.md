# FeignExceptionConverter

`guru.nicks.commons.feign.mapper.FeignExceptionConverter` — module `commons-feign-starter`.

Converter from a raw `FeignException` to your `BusinessException` hierarchy, based on the exception's HTTP status.
Use it outside the Feign call path — e.g. when a `FeignException` was caught (or stored) earlier and you need to turn
it into a proper business exception without re-issuing the request.

## Overview

- Implements `ExceptionConverter<FeignException, BusinessException>` (the generic conversion contract from
  `commons-utils`), so it plugs into any component accepting exception converters.
- Constructor takes a `BiFunction<Integer, Throwable, BusinessException>` — the same status-to-exception mapper used
  by `FeignErrorDecoder`, keeping both paths consistent.
- Status normalization: `-1` (request never sent because of an `IOException`, see
  `FeignException.errorExecuting(...)`) becomes `504 GATEWAY_TIMEOUT`; any other status is passed through unchanged.
- The original `FeignException` is handed to the mapper as the second (`Throwable`) argument, so mapped exceptions
  keep it as their cause.

## Quick Start

```java
import guru.nicks.commons.feign.mapper.FeignExceptionConverter;

import guru.nicks.commons.exception.BusinessException;

import feign.FeignException;

import java.util.function.BiFunction;

import org.springframework.http.HttpStatus;

// shared mapper: status -> business exception (e.g. 404 -> NotFoundException)
BiFunction<Integer, Throwable, BusinessException> statusMapper = /* injected */ null;

FeignExceptionConverter converter = new FeignExceptionConverter(statusMapper);
BusinessException businessException = converter.convert(feignException);
```

## Examples

### Converting a stored FeignException

```java
import guru.nicks.commons.feign.mapper.FeignExceptionConverter;

import guru.nicks.commons.exception.BusinessException;

import feign.FeignException;

import org.springframework.stereotype.Service;

@Service
public class OrderAuditService {

    private final FeignExceptionConverter converter;

    public OrderAuditService(FeignExceptionConverter converter) {
        this.converter = converter;
    }

    public BusinessException explain(FeignException storedException) {
        return converter.convert(storedException);
        // 404  -> e.g. NotFoundException (mapped from status 404)
        // -1   -> exception mapped from status 504 (GATEWAY_TIMEOUT)
    }
}
```

### Status-mapping contract

The mapper receives the (normalized) HTTP status code plus the original exception; it must not return `null`:

```java
import guru.nicks.commons.feign.mapper.FeignExceptionConverter;

import guru.nicks.commons.exception.BusinessException;
import guru.nicks.commons.exception.http.BadRequestException;
import guru.nicks.commons.exception.http.NotFoundException;

import java.util.function.BiFunction;

import org.springframework.http.HttpStatus;

BiFunction<Integer, Throwable, BusinessException> statusMapper = (status, cause) -> {
    if (status == HttpStatus.NOT_FOUND.value()) {
        return new NotFoundException(cause);
    }
    return new BadRequestException(cause);   // fallback for any other status
};
```

## Notes

- Unlike `FeignErrorDecoder`, this class performs no retry decision and no 500 → 502 rewrite — it is a pure
  status-to-exception conversion of an already-materialized `FeignException`.
- The `-1` → `504 GATEWAY_TIMEOUT` normalization mirrors `FeignErrorDecoder` and `HttpStatusRetrieverVisitor`, so all
  three components agree on how "request never sent" is reported.

## See Also

- [FeignErrorDecoder](../decoder/FeignErrorDecoder.md) — same mapper contract, applied inside the Feign call
- [HttpStatusRetrieverVisitor](../decoder/HttpStatusRetrieverVisitor.md) — extracts the status from arbitrary exceptions
- [FeignExceptionParser](../decoder/FeignExceptionParser.md) — full chain analysis incl. remote bodies
- [Module README](../../../../../../README.md)
- Cucumber tests:
  [FeignExceptionConverter.feature](../../../../../../src/test/resources/cucumber/FeignExceptionConverter.feature)
