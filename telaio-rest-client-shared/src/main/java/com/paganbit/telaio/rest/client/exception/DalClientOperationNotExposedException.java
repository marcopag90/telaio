package com.paganbit.telaio.rest.client.exception;

import org.springframework.http.HttpMethod;

import java.util.Set;

/**
 * Thrown when the target DAL does not expose the operation: a {@code 405} with the {@code Allow} header, or
 * a bodyless {@code 404} when the URI exposes nothing.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
// S110: depth comes from the JDK exception chain
// Telaio adds two levels (DalClientException, DalClientResponseException).
@SuppressWarnings("java:S110")
public class DalClientOperationNotExposedException extends DalClientResponseException {

    private final transient Set<HttpMethod> allowedMethods;

    /**
     * Creates the exception.
     *
     * @param message        the message
     * @param statusCode     the HTTP status code
     * @param allowedMethods the methods of the {@code Allow} header, possibly empty
     */
    public DalClientOperationNotExposedException(
        String message,
        int statusCode,
        Set<HttpMethod> allowedMethods
    ) {
        super(message, statusCode, null);
        this.allowedMethods = Set.copyOf(allowedMethods);
    }

    /**
     * Returns the HTTP methods the URI still exposes.
     *
     * @return the methods, empty for the {@code 404} case
     */
    public Set<HttpMethod> allowedMethods() {
        return allowedMethods;
    }
}
