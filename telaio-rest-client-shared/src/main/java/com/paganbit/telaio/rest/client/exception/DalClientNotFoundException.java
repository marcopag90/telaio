package com.paganbit.telaio.rest.client.exception;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ProblemDetail;

/**
 * Thrown on a {@code 404} response with a problem body: the entity, or the DAL, does not exist.
 *
 * <p>{@code readOne} returns empty instead.</p>
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
// S110: depth comes from the JDK exception chain
// Telaio adds two levels (DalClientException, DalClientResponseException).
@SuppressWarnings("java:S110")
public class DalClientNotFoundException extends DalClientResponseException {

    /**
     * Creates the exception.
     *
     * @param message       the message
     * @param statusCode    the HTTP status code
     * @param problemDetail the problem body, or {@code null}
     */
    public DalClientNotFoundException(
        String message,
        int statusCode,
        @Nullable ProblemDetail problemDetail
    ) {
        super(message, statusCode, problemDetail);
    }
}
