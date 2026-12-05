# BugfixSortPageableEncoder

`guru.nicks.commons.feign.BugfixSortPageableEncoder` — module `commons-feign-starter`.

Feign encoder for Spring Data `Pageable` / `Sort` arguments that sends the sort expression as a single CSV query
parameter (`sort=id,DESC`) instead of two separate ones (`sort=id&sort=DESC`). Reach for it when a backend rejects
repeated `sort` parameters or when sort direction gets lost in transit.

## Overview

- Extends `PageableSpringEncoder` (Spring Cloud OpenFeign), so all page/size/sort encoding of the parent is preserved.
- Constructor wires the page/size/sort query-parameter names from Spring Boot's `DataWebProperties`
  (`spring.data.web.*`), so requests match what the server side expects.
- While encoding, `RequestTemplate.collectionFormat()` is temporarily switched to `CollectionFormat.CSV` and restored
  afterwards, which is what collapses `sort=id,DESC` into one parameter.
- Registered out of the box by `CommonsFeignAutoConfiguration` as the Feign `Encoder`, wrapping a `SpringEncoder`.

## Quick Start

Usually you do not instantiate it yourself — the starter's auto-configuration installs this bean for every Feign
client. To build it manually:

```java
import guru.nicks.commons.feign.BugfixSortPageableEncoder;

import feign.codec.Encoder;
import org.springframework.boot.data.autoconfigure.web.DataWebProperties;
import org.springframework.cloud.openfeign.support.SpringEncoder;

Encoder encoder = new BugfixSortPageableEncoder(
        new SpringEncoder(messageConverters),   // feign.httpmessageconverters.FeignHttpMessageConverters
        dataWebProperties);                     // injected by Spring Boot
```

## Examples

### Paging a Feign client method

With the encoder installed, `Pageable` / `Sort` arguments are serialized with the parameter names taken from
`DataWebProperties` (`page`, `size`, `sort` by default) and one `sort` parameter per sort field:

```java
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

Sort sort = Sort.by(Sort.Order.desc("id"));

// outgoing request line:
// GET /orders?page=0&size=20&sort=id,DESC
feignClient.findOrders(PageRequest.of(0, 20, sort));
```

### Effect of the CSV collection format

Without this encoder (default `PageableSpringEncoder` behavior with the EXPLODED collection format), the same call
produces two query parameters, and many servers read the second `sort` value (`DESC`) as a field name:

```
sort=id&sort=DESC
```

With this encoder, the collection format is switched to `CollectionFormat.CSV` for the duration of `encode(...)` and
restored to its original value afterwards, so other parts of the request template keep their format.

## Notes

- The constructor reads `springDataWebProperties.getPageable().getPageParameter()`,
  `.getSizeParameter()` and `springDataWebProperties.getSort().getSortParameter()` — align your
  `spring.data.web.*` properties if you renamed those parameters server-side.
- Sort directions are encoded in Spring Data Web style (`id,DESC`), i.e. field and direction joined by a comma in a
  single parameter value.
- Only the collection format is changed; bodies of non-pageable requests are delegated untouched to the wrapped
  `Encoder`.

## See Also

- [CommonsFeignAutoConfiguration](config/CommonsFeignAutoConfiguration.md) — installs this encoder for all Feign clients
- [FeignRetryer](FeignRetryer.md), [FeignLogger](FeignLogger.md) — other Feign SPI customizations of this starter
- [Module README](../../../../../README.md)
