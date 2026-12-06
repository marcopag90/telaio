package com.paganbit.telaio.core.validation;

import com.paganbit.telaio.core.exception.DalEntityValidationException;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.Validator;

import java.util.List;
import java.util.Objects;

/**
 * Default {@link DalValidator}: bean validation through Spring's {@link Validator}, with field
 * errors reported under their JSON wire names.
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public class DefaultDalValidator implements DalValidator {

    private final Validator validator;
    private final JsonPropertyPathResolver pathResolver;

    /**
     * Creates the validator.
     *
     * @param validator    the Spring validator that checks the constraints
     * @param pathResolver the resolver that translates field names to JSON names
     * @throws NullPointerException if either argument is {@code null}
     */
    public DefaultDalValidator(Validator validator, JsonPropertyPathResolver pathResolver) {
        this.validator = Objects.requireNonNull(validator, "Validator must not be null");
        this.pathResolver = Objects.requireNonNull(pathResolver, "JsonPropertyPathResolver must not be null");
    }

    @Override
    public void validate(Object target, Class<?> type) throws DalEntityValidationException {
        final var beanPropertyBindingResult = new BeanPropertyBindingResult(target, type.getSimpleName());
        validator.validate(target, beanPropertyBindingResult);
        if (beanPropertyBindingResult.hasErrors()) {
            List<FieldError> errors = beanPropertyBindingResult.getFieldErrors().stream()
                .map(error -> withJsonFieldName(type, error))
                .toList();
            throw new DalEntityValidationException(errors);
        }
    }

    /**
     * Rewrites the field name of an error to its JSON name; the error is returned unchanged when the
     * path cannot be translated.
     */
    private FieldError withJsonFieldName(Class<?> type, FieldError error) {
        String javaField = error.getField();
        String jsonField;
        try {
            jsonField = pathResolver.toJsonPath(type, javaField, false);
        } catch (RuntimeException ex) {
            jsonField = null;
        }
        if (jsonField == null || jsonField.equals(javaField)) {
            return error;
        }
        return new FieldError(
            error.getObjectName(),
            jsonField,
            error.getRejectedValue(),
            error.isBindingFailure(),
            error.getCodes(),
            error.getArguments(),
            error.getDefaultMessage()
        );
    }
}
