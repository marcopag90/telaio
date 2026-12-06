package com.paganbit.telaio.rest.client.exception;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ProblemDetail;

/**
 * Thrown on a non-2xx response that no subclass covers.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public class DalClientResponseException extends DalClientException {

    private final int statusCode;
    private final transient @Nullable ProblemDetail problemDetail;

    /**
     * Creates the exception.
     *
     * @param message       the message
     * @param statusCode    the HTTP status code
     * @param problemDetail the problem body, or {@code null}
     */
    public DalClientResponseException(
        String message,
        int statusCode,
        @Nullable ProblemDetail problemDetail
    ) {
        super(message);
        this.statusCode = statusCode;
        this.problemDetail = problemDetail;
    }

    /**
     * Returns the HTTP status code of the response.
     *
     * @return the status code
     */
    public int statusCode() {
        return statusCode;
    }

    /**
     * Returns the problem body of the response.
     *
     * @return the problem, or {@code null} without an {@code application/problem+json} body
     */
    public @Nullable ProblemDetail problemDetail() {
        return problemDetail;
    }
}
