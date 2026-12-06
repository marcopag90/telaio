package com.paganbit.telaio.core.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.validation.FieldError;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DalFailureKind}: each recognized failure maps to its kind, anything else is a server error,
 * and every kind but {@code SERVER_ERROR} is a client fault.
 */
class DalFailureKindTest {

    @Test
    void of_withValidationException_isValidation() {
        DalEntityValidationException failure = new DalEntityValidationException(List.of(
            new FieldError("product", "name", "", false, null, null, "must not be blank")));

        assertThat(DalFailureKind.of(failure)).isEqualTo(DalFailureKind.VALIDATION);
    }

    @Test
    void of_withInvalidFilter_isValidation() {
        assertThat(DalFailureKind.of(DalInvalidFilterException.unknownField("nope", "nope")))
            .isEqualTo(DalFailureKind.VALIDATION);
        assertThat(DalFailureKind.of(new DalInvalidFilterException("Invalid filter expression",
            new IllegalArgumentException("bad literal"))))
            .isEqualTo(DalFailureKind.VALIDATION);
    }

    @Test
    void of_withInvalidSort_isValidation() {
        assertThat(DalFailureKind.of(DalInvalidSortException.unknownProperty("nope", "nope")))
            .isEqualTo(DalFailureKind.VALIDATION);
        assertThat(DalFailureKind.of(DalInvalidSortException.notSortable("tags")))
            .isEqualTo(DalFailureKind.VALIDATION);
    }

    @Test
    void of_withEntityNotFound_isNotFound() {
        assertThat(DalFailureKind.of(new DalEntityNotFoundException(Object.class, 42L)))
            .isEqualTo(DalFailureKind.NOT_FOUND);
    }

    @Test
    void of_withOptimisticLockingFailure_isConflict() {
        assertThat(DalFailureKind.of(
            new OptimisticLockingFailureException("Row was updated by another transaction")))
            .isEqualTo(DalFailureKind.CONFLICT);
    }

    @Test
    void of_withAnyOtherFailure_isServerError() {
        assertThat(DalFailureKind.of(new RuntimeException("boom")))
            .isEqualTo(DalFailureKind.SERVER_ERROR);
        assertThat(DalFailureKind.of(new IllegalStateException("broken")))
            .isEqualTo(DalFailureKind.SERVER_ERROR);
    }

    @Test
    void isClientFault_isTrueForEveryKindButServerError() {
        assertThat(DalFailureKind.VALIDATION.isClientFault()).isTrue();
        assertThat(DalFailureKind.NOT_FOUND.isClientFault()).isTrue();
        assertThat(DalFailureKind.CONFLICT.isClientFault()).isTrue();
        assertThat(DalFailureKind.SERVER_ERROR.isClientFault()).isFalse();
    }
}
