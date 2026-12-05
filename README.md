# [Nicks.Guru](https://nicks.guru) Commons Feign Starter

![Latest version](https://img.shields.io/maven-central/v/guru.nicks.commons/feign-starter?filter=!25.*&label=Latest%20version:&cacheSeconds=10800)
:rocket:
![Release date](https://img.shields.io/maven-central/last-update/guru.nicks.commons/feign-starter?label=&color=orange&cacheSeconds=10800)

Starter for working with Feign clients.

## Versioning

The version format is inspired by [Scalver](https://scalver.org) and looks like `M.yymmdd.N` (in UTC timezone), where:

* `M`  - major version, same as in [SemVer](https://semver.org): starts from 0, increments in case of backwards
  incompatibility
* `yy` - year minus 2000: 25 for 2025, 100 for 2100
* `mm` - month (zero-padded): 01 = Jan, 02 = Feb, 12 = Dec
* `dd` - day of month (zero-padded): 01 to 31
* `N`  - incremental build number, starts from 0 every day

## Usage

See full version history on
[Maven Central](https://central.sonatype.com/namespace/guru.nicks.commons), use as follows:

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>guru.nicks.commons</groupId>
            <artifactId>bom</artifactId>
            <!-- 400.* for Sprint Boot 4; 300.* for Spring Boot 3 -->
            <version>400.261119.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
      <groupId>guru.nicks.commons</groupId>
      <artifactId>feign-starter</artifactId>
  </dependency>
</dependencies>
```

## Documentation

To browse the API documentation, click [here](https://nicks.guru/commons/feign-starter/apidocs).

This software adheres to the BDD (Behavior-Driven Development) approach. See module usage examples in Cucumber
test [scenarios](src/test/resources/cucumber/) and [steps](src/test/java/guru/nicks/cucumber/).

### Usage Examples

Copy-paste-ready boilerplate for the classes of this module, one page per class (docs mirror the package structure, so
`guru.nicks.commons.feign.injector.BasicAuthInjector` lives at
`docs/guru/nicks/commons/feign/injector/BasicAuthInjector.md`).

#### `guru.nicks.commons.feign` — Feign SPI customizations

| Class                                                                                   | Purpose                                                                                            |
|-----------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------|
| [BugfixSortPageableEncoder](docs/guru/nicks/commons/feign/BugfixSortPageableEncoder.md) | Feign encoder sending `sort=id,DESC` as a single query parameter instead of repeated `sort` params |
| [FeignLogger](docs/guru/nicks/commons/feign/FeignLogger.md)                             | Feign logger that always logs (masked) bodies and never headers; `Level.NONE` turns it off         |
| [FeignRetryer](docs/guru/nicks/commons/feign/FeignRetryer.md)                           | Exponential-backoff retryer with per-attempt error logging                                         |

#### `guru.nicks.commons.feign.config` — auto-configuration

| Class                                                                                                  | Purpose                                                                                        |
|--------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------|
| [CommonsFeignAutoConfiguration](docs/guru/nicks/commons/feign/config/CommonsFeignAutoConfiguration.md) | Auto-configures Feign log level, sort-aware encoder, retryer and header mapper for all clients |

#### `guru.nicks.commons.feign.decoder` — error decoding / exception parsing

| Class                                                                                                   | Purpose                                                                                                      |
|---------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------|
| [FailedRemoteCallParserVisitor](docs/guru/nicks/commons/feign/decoder/FailedRemoteCallParserVisitor.md) | Reflection visitor dissecting an exception chain into original/local/remote exception parts                  |
| [FeignErrorDecoder](docs/guru/nicks/commons/feign/decoder/FeignErrorDecoder.md)                         | Maps HTTP statuses to `BusinessException`s and wraps retryable (5xx non-POST) errors in `RetryableException` |
| [FeignExceptionParser](docs/guru/nicks/commons/feign/decoder/FeignExceptionParser.md)                   | Reconstructs the remote business exception from an exception chain; `getDeepCause()` to rethrow              |
| [HttpStatusRetrieverVisitor](docs/guru/nicks/commons/feign/decoder/HttpStatusRetrieverVisitor.md)       | Pulls `HttpStatus` out of `BusinessException` / `FeignException` / `ResponseStatusException`                 |

#### `guru.nicks.commons.feign.domain` — domain objects & properties

| Class                                                                                | Purpose                                                                                                  |
|--------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------|
| [ExpirableHeader](docs/guru/nicks/commons/feign/domain/ExpirableHeader.md)           | Immutable header value with optional prefix and expiration instant (`null` = eternal)                    |
| [FailedRemoteCall](docs/guru/nicks/commons/feign/domain/FailedRemoteCall.md)         | Original/local/remote view of a failed remote call; `getDeepCause()` picks the most meaningful exception |
| [FeignRetryProperties](docs/guru/nicks/commons/feign/domain/FeignRetryProperties.md) | Validated `spring.cloud.openfeign.retry.*` properties (initial/max delay, max attempts)                  |

#### `guru.nicks.commons.feign.injector` — request header injectors

| Class                                                                                                        | Purpose                                                                                              |
|--------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------|
| [BasicAuthInjector](docs/guru/nicks/commons/feign/injector/BasicAuthInjector.md)                             | Injects a precomputed Basic Auth `Authorization` header into every request                           |
| [ExpirableFeignHeaderInjector](docs/guru/nicks/commons/feign/injector/ExpirableFeignHeaderInjector.md)       | Cached, asynchronously refreshed, retried expiring headers with stale serving and failure policies   |
| [FeignHeaderInjector](docs/guru/nicks/commons/feign/injector/FeignHeaderInjector.md)                         | `RequestInterceptor` contract: inject header name + value, blank values skipped                      |
| [FeignHeaderRefreshException](docs/guru/nicks/commons/feign/injector/FeignHeaderRefreshException.md)         | Thrown when all header refresh attempts failed and no usable cached value remains (FAIL_FAST policy) |
| [OAuth2AuthorizationCodeInjector](docs/guru/nicks/commons/feign/injector/OAuth2AuthorizationCodeInjector.md) | Full OAuth2 authorization-code flow (auth code + token exchange) behind a Feign header               |
| [OAuth2ClientCredentialsInjector](docs/guru/nicks/commons/feign/injector/OAuth2ClientCredentialsInjector.md) | OAuth2 client-credentials flow for server-to-server Feign calls                                      |

#### `guru.nicks.commons.feign.mapper` — converters / MapStruct mappers

| Class                                                                                      | Purpose                                                                                                 |
|--------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------|
| [ExpirableHeaderMapper](docs/guru/nicks/commons/feign/mapper/ExpirableHeaderMapper.md)     | MapStruct: `OAuth2AccessTokenDto` to `ExpirableHeader` (`Bearer ` prefix, expiration from `expires_in`) |
| [FeignExceptionConverter](docs/guru/nicks/commons/feign/mapper/FeignExceptionConverter.md) | Converts `FeignException` to `BusinessException` by HTTP status (`-1` becomes 504)                      |

## AI Tip

Grab a 10% discount on **GLM Coding Plan**.

🚀 Full support for 10+ top coding tools such as Claude Code, Cursor, Cline, Kilo Code, Roo Code.
**[Subscribe now](https://z.ai/subscribe?ic=FQFBJRY7RM)** and take advantage of the limited-time offer.

![score](assets/glm47-score.png)

## Disclaimer

THIS CODE IS PROVIDED "AS IS" WITHOUT WARRANTY OF ANY KIND, EITHER EXPRESSED OR IMPLIED, INCLUDING BUT NOT LIMITED
TO THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE. USE AT YOUR OWN RISK.

Copyright © 2025-2026 [nicks.guru](https://nicks.guru). All rights reserved.
