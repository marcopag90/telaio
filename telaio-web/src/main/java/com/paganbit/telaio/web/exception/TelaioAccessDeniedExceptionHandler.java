package com.paganbit.telaio.web.exception;

import com.paganbit.telaio.web.DalRestApiV1Controller;
import io.swagger.v3.oas.annotations.Hidden;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps {@link AccessDeniedException} to a {@code 403} {@link ProblemDetail} without detail, on
 * {@link DalRestApiV1Controller} only.
 *
 * <p>The reason of the denial is never written to the response.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@RestControllerAdvice(assignableTypes = DalRestApiV1Controller.class)
@Order(1000)
@Hidden
public class TelaioAccessDeniedExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TelaioAccessDeniedExceptionHandler.class);

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        // The reason stays server-side; telaio-audit is the durable trail of the denials.
        log.debug("Access denied: {}", ex.getMessage());
        return ProblemDetail.forStatus(HttpStatus.FORBIDDEN);
    }
}
