# FeignLogger

`guru.nicks.commons.feign.FeignLogger` — module `commons-feign-starter`.

Feign `Logger` implementation that logs requests and responses with bodies but never headers. Use it instead of the
default Feign logger when you need full request/response visibility in logs without leaking sensitive headers such as
`Authorization` tokens.

## Overview

- `Level.NONE` (from `feign.client.config.default.loggerLevel`) turns logging off; all other levels behave identically
  (the default `Logger` grades output by level, this one does not).
- Request and response bodies are always logged, after sensitive JSON fields are masked via
  `JsonUtils.maskSensitiveJsonFields(byte[])`.
- Request and response headers are never logged; only the response HTTP status (and reason, e.g. `Not Found` for 404)
  appears.
- HTTP 4xx/5xx responses are logged at `ERROR` level, everything else at `INFO`; `IOException`s are logged at `ERROR`
  with a compact stack trace (`ExceptionUtils.formatWithCompactStackTrace`).
- Puts the application name into MDC (`LogContext.APP_NAME`) before logging, when available.
- `logAndRebufferResponse(...)` rebuilds the response body after reading it, so the caller can still read it; on read
  failure the original response is returned with an empty logged body.

## Quick Start

Declare it as a bean in your Feign client configuration (a plain class, not annotated `@Configuration`, referenced via
`@FeignClient(configuration = ...)`), or globally in a configuration class:

```java
import guru.nicks.commons.feign.FeignLogger;

import feign.Logger;

import java.net.URI;
import java.util.function.Function;

@Bean
public Logger feignLogger() {
    // resolver: Spring Cloud service name -> concrete URL
    Function<String, URI> serviceNameToUrl = url -> URI.create(url);
    return new FeignLogger(serviceNameToUrl);
}
```

Logging is only emitted when the Feign log level is not `Level.NONE`:

```yaml
feign:
  client:
    config:
      default:
        loggerLevel: BASIC   # anything but NONE enables FeignLogger output
```

## Examples

### Log output shape

Requests log method + resolved URL and, when present, the masked body:

```
Sending request [GET http://order-service/orders] 
Sending request [POST http://order-service/orders] with body: {"cardNumber":"***","amount":42}
```

Responses log status, URL, elapsed time and masked body:

```
Received response [200 OK] from [GET http://order-service/orders] in 0.354s: [...]
Received empty response [401 Unauthorized] from [POST http://auth-service/token] in 0.101s
```

4xx/5xx go to the `ERROR` logger, all other statuses to `INFO`.

### Service-name-to-URL resolver

The constructor takes `Function<String, URI>` which is applied to the raw request URL. In a Spring Cloud setup the URL
may reference a service name rather than a host, so the resolver lets you render it as a concrete, loggable URL:

```java
import guru.nicks.commons.feign.FeignLogger;

import feign.Logger;

import java.net.URI;
import java.util.function.Function;

Function<String, URI> resolver = url -> URI.create(url.replace("order-service", "order-service.internal:8080"));
FeignLogger logger = new FeignLogger(resolver);
```

### Turning logging off per client

`Level.NONE` short-circuits `logRequest`, `logAndRebufferResponse` and `logIOException` before any work is done — the
response is returned untouched:

```java
import feign.Logger;

// in a per-client Feign configuration
@Bean
public Logger.Level noFeignLogging() {
    return Logger.Level.NONE;
}
```

## Notes

- URL percent-escapes in log messages (e.g. `%2C` for `,`) are handled defensively before `String.format` to avoid
  `UnknownFormatConversionException`: `%` followed by digits/lowercase letter is escaped to `%25...`.
- If the response body cannot be read (`IOException`, e.g. `InterruptedIOException`), the exception is swallowed — the
  empty body is logged and the original response object returned, so retries keep working.
- Empty bodies (e.g. HTTP 401 responses without body) are logged as `Received empty response [...]` without a `%s`
  payload.
- Elapsed time is rendered as seconds via `TimeUtils.convertMillisToSeconds`.

## See Also

- [CommonsFeignAutoConfiguration](config/CommonsFeignAutoConfiguration.md) — registers the `Logger.Level` bean
- [FeignRetryer](FeignRetryer.md) — retries whose failures show up in this logger at `ERROR` level
- [Module README](../../../../../README.md)
- Cucumber tests: [FeignLogger.feature](../../../../../src/test/resources/cucumber/FeignLogger.feature)
