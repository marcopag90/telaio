package com.paganbit.telaio.web.exception;

import com.paganbit.telaio.core.exception.*;
import com.paganbit.telaio.core.registry.DalDefinitionRegistry;
import com.paganbit.telaio.rest.contract.DalIdCodecException;
import com.paganbit.telaio.rest.contract.v1.DalApiV1;
import com.paganbit.telaio.rest.contract.v1.ValidationError;
import com.paganbit.telaio.web.DalRestApiV1Controller;
import com.paganbit.telaio.web.DalRestOperationMapping;
import com.paganbit.telaio.web.channel.DalRestChannelDefinition;
import com.turkraft.springfilter.parser.InvalidSyntaxException;
import io.swagger.v3.oas.annotations.Hidden;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Set;

/**
 * Translates the exceptions of the REST channel into RFC 9457 {@link ProblemDetail} responses, on
 * {@link DalRestApiV1Controller} only.
 *
 * <p>Client faults are logged at {@code DEBUG}, server faults at {@code WARN}. The bodies carry a generic
 * detail, except the not-found {@code 404}, which carries the message of the exception; the specifics stay
 * in the log. Access denials are handled by {@link TelaioAccessDeniedExceptionHandler}.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@RestControllerAdvice(assignableTypes = DalRestApiV1Controller.class)
@Order(1000)
@Hidden
public class TelaioWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TelaioWebExceptionHandler.class);

    private final DalDefinitionRegistry definitions;
    private final DalRestChannelDefinition restChannel;

    /**
     * Creates the handler.
     *
     * @param definitions the registry of the DAL definitions
     * @param restChannel the definition of the REST channel
     */
    public TelaioWebExceptionHandler(DalDefinitionRegistry definitions, DalRestChannelDefinition restChannel) {
        this.definitions = definitions;
        this.restChannel = restChannel;
    }

    /**
     * Maps a validation failure to {@code 400}, with the field errors.
     */
    @ExceptionHandler(DalEntityValidationException.class)
    ProblemDetail handleEntityValidationException(DalEntityValidationException ex) {
        // Field names only, never the rejected values, which may be sensitive
        log.debug("Request validation failed ({} field error(s): {})",
            ex.getErrors().size(), ex.getErrors().stream().map(FieldError::getField).toList());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        problem.setProperty(DalApiV1.PROBLEM_PROPERTY_ERRORS, toValidationErrors(ex.getErrors()));
        return problem;
    }

    /**
     * Maps a malformed filter expression to {@code 400}.
     */
    @ExceptionHandler(InvalidSyntaxException.class)
    ProblemDetail handleInvalidFilterSyntax(InvalidSyntaxException ex) {
        log.debug("Malformed filter expression rejected: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed filter expression");
    }

    /**
     * Maps a filter the entity, the backend, or the principal cannot honor to {@code 400}.
     */
    @ExceptionHandler(DalInvalidFilterException.class)
    ProblemDetail handleInvalidFilter(DalInvalidFilterException ex) {
        // The type of the cause tells the cases apart; its message may echo the rejected literal
        log.debug("Invalid filter expression rejected: {} ({})", ex.getMessage(),
            ex.getCause() != null ? ex.getCause().getClass().getName() : "no cause");
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid filter expression");
    }

    /**
     * Maps a sort the entity, the backend, or the principal cannot honor to {@code 400}.
     */
    @ExceptionHandler(DalInvalidSortException.class)
    ProblemDetail handleInvalidSort(DalInvalidSortException ex) {
        log.debug("Invalid sort parameter rejected: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid sort parameter");
    }

    /**
     * Maps a malformed id path segment to {@code 400}.
     */
    @ExceptionHandler(DalIdCodecException.class)
    ProblemDetail handleMalformedId(DalIdCodecException ex) {
        log.debug("Malformed resource identifier rejected: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed resource identifier");
    }

    /**
     * Maps a missing entity or DAL to {@code 404}.
     */
    // DalNotFoundException extends DalRegistryException; Spring picks the most specific handler, so it
    // lands here while every other registry failure falls through to the 500 handler.
    @ExceptionHandler({DalEntityNotFoundException.class, DalNotFoundException.class})
    ProblemDetail handleNotFound(RuntimeException ex) {
        log.debug("Resource not found: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * Maps a concurrent modification of a versioned entity to {@code 409}.
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail handleOptimisticLockingFailure(OptimisticLockingFailureException ex) {
        log.debug("Concurrent modification detected: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT, "The resource was modified concurrently; re-read and retry");
    }

    /**
     * Maps any other registry failure to {@code 500}; the cause is logged, never exposed.
     */
    @ExceptionHandler(DalRegistryException.class)
    ProblemDetail handleRegistryException(DalRegistryException ex) {
        log.warn("DAL registry resolution failed", ex);
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
    }

    /**
     * Maps a non-exposed operation to {@code 405} with the {@code Allow} header, or to {@code 404} when the
     * URI serves nothing, both with an empty body.
     */
    @ExceptionHandler(DalOperationNotExposedException.class)
    ResponseEntity<Void> handleOperationNotExposed(DalOperationNotExposedException ex) {
        Set<HttpMethod> allowed = allowedMethods(ex);
        log.debug("Operation not exposed (dal={}, attempted={}, allowed={})",
            ex.dalName(), ex.operation(), allowed);
        if (allowed.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
            .allow(allowed.toArray(HttpMethod[]::new))
            .build();
    }

    /**
     * Returns the methods the URI still serves; an unknown DAL name serves none.
     */
    private Set<HttpMethod> allowedMethods(DalOperationNotExposedException ex) {
        try {
            Class<?> dalClass = definitions.getDefinitionByName(ex.dalName()).dalClass();
            return DalRestOperationMapping.allowedMethods(restChannel.exposedOperations(dalClass), ex.operation());
        } catch (DalNotFoundException unknownDal) {
            return Set.of();
        }
    }

    private List<ValidationError> toValidationErrors(List<FieldError> fieldErrors) {
        return fieldErrors.stream()
            .map(fieldError -> new ValidationError(
                fieldError.getObjectName(),
                fieldError.getField(),
                fieldError.getRejectedValue(),
                fieldError.getDefaultMessage()))
            .toList();
    }
}
