package guru.nicks.commons.feign.domain;

import guru.nicks.commons.utils.auth.AuthUtils;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.ToString;
import lombok.Value;
import lombok.experimental.NonFinal;

import java.time.Instant;

@Value
@NonFinal
@Builder(toBuilder = true)
// protected (not public) to allow subclassing outside this package, e.g. negative cache entries
@AllArgsConstructor(access = AccessLevel.PROTECTED)
public class ExpirableHeader {

    /**
     * For example, {@value AuthUtils#BEARER_AUTH_PREFIX}.
     */
    String valuePrefix;

    /**
     * The raw header value (e.g. an access token). Excluded from {@link #toString()} to prevent it from leaking into
     * logs or exception messages.
     */
    @ToString.Exclude
    String value;

    Instant issuedDate;

    /**
     * {@code null} means no expiration
     */
    Instant expirationDate;

}
