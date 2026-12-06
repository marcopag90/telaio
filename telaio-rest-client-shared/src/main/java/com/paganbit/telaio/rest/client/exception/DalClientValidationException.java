package com.paganbit.telaio.rest.client.exception;

import com.paganbit.telaio.rest.contract.v1.ValidationError;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ProblemDetail;

import java.util.List;

/**
 * Thrown on a {@code 400} response with the {@code errors} extension: the payload failed validation.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
// S110: depth comes from the JDK exception chain
// Telaio adds two levels (DalClientException, DalClientResponseException).
@SuppressWarnings("java:S110")
public class DalClientValidationException extends DalClientResponseException {

    private final transient List<ValidationError> errors;

    /**
     * Creates the exception.
     *
     * @param message       the message
     * @param statusCode    the HTTP status code
     * @param problemDetail the problem body, or {@code null}
     * @param errors        the field errors
     */
    public DalClientValidationException(
        String message,
        int statusCode,
        @Nullable ProblemDetail problemDetail,
        List<ValidationError> errors
    ) {
        super(message, statusCode, problemDetail);
        this.errors = List.copyOf(errors);
    }

    /**
     * Returns the field errors.
     *
     * @return the errors, possibly empty
     */
    public List<ValidationError> errors() {
        return errors;
    }
}
