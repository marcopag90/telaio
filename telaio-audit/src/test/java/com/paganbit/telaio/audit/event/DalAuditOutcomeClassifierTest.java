package com.paganbit.telaio.audit.event;

import com.paganbit.telaio.core.exception.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityDalAuditOutcomeClassifier} and {@link DefaultDalAuditOutcomeClassifier}:
 * the outcome of each failure kind.
 */
class DalAuditOutcomeClassifierTest {

    private final SecurityDalAuditOutcomeClassifier securityClassifier =
        new SecurityDalAuditOutcomeClassifier();
    private final DefaultDalAuditOutcomeClassifier defaultClassifier =
        new DefaultDalAuditOutcomeClassifier();

    @Test
    void accessDenied_isDenied() {
        assertThat(securityClassifier.classify(new AccessDeniedException("forbidden")))
            .isEqualTo(DalAuditOutcome.DENIED);
    }

    @Test
    void accessDeniedSubclass_isDenied() {
        // Telaio's DalAccessDeniedException extends AccessDeniedException just like this stub
        AccessDeniedException subclass = new AccessDeniedException("forbidden") {
        };

        assertThat(securityClassifier.classify(subclass)).isEqualTo(DalAuditOutcome.DENIED);
    }

    @Test
    void otherFailure_isError() {
        assertThat(securityClassifier.classify(new RuntimeException("boom")))
            .isEqualTo(DalAuditOutcome.ERROR);
    }

    @Test
    void defaultClassifier_classifiesAccessDeniedAsError() {
        assertThat(defaultClassifier.classify(new AccessDeniedException("forbidden")))
            .isEqualTo(DalAuditOutcome.ERROR);
        assertThat(defaultClassifier.classify(new RuntimeException("boom")))
            .isEqualTo(DalAuditOutcome.ERROR);
    }

    @Test
    void validationFailure_isValidation_forBothClassifiers() {
        DalEntityValidationException failure = new DalEntityValidationException(List.of(
            new FieldError("product", "name", "", false, null, null, "must not be blank")));

        assertThat(defaultClassifier.classify(failure)).isEqualTo(DalAuditOutcome.VALIDATION);
        assertThat(securityClassifier.classify(failure)).isEqualTo(DalAuditOutcome.VALIDATION);
    }

    @Test
    void invalidFilter_isValidation_forBothClassifiers() {
        DalInvalidFilterException failure = DalInvalidFilterException.unknownField("nope", "nope");

        assertThat(defaultClassifier.classify(failure)).isEqualTo(DalAuditOutcome.VALIDATION);
        assertThat(securityClassifier.classify(failure)).isEqualTo(DalAuditOutcome.VALIDATION);
    }

    @Test
    void filterOnNonReadableField_isDenied_forSecurity_andValidation_forDefault() {
        // Same wire answer as an unknown field, but for audit it is an authorization signal: probing
        // hidden fields through q= is recorded as DENIED where an authorization concept exists.
        DalFilterFieldNotReadableException probing = new DalFilterFieldNotReadableException("cost_price");

        assertThat(securityClassifier.classify(probing)).isEqualTo(DalAuditOutcome.DENIED);
        assertThat(defaultClassifier.classify(probing)).isEqualTo(DalAuditOutcome.VALIDATION);
    }

    @Test
    void invalidSort_isValidation_forBothClassifiers() {
        DalInvalidSortException failure = DalInvalidSortException.unknownProperty("nope", "nope");

        assertThat(defaultClassifier.classify(failure)).isEqualTo(DalAuditOutcome.VALIDATION);
        assertThat(securityClassifier.classify(failure)).isEqualTo(DalAuditOutcome.VALIDATION);
    }

    @Test
    void sortOnNonReadableProperty_isDenied_forSecurity_andValidation_forDefault() {
        // Same wire answer as an unknown sort property, but for audit it is an authorization signal:
        // probing hidden fields through sort= is recorded as DENIED where an authorization concept exists.
        DalSortFieldNotReadableException probing = new DalSortFieldNotReadableException("cost_price");

        assertThat(securityClassifier.classify(probing)).isEqualTo(DalAuditOutcome.DENIED);
        assertThat(defaultClassifier.classify(probing)).isEqualTo(DalAuditOutcome.VALIDATION);
    }

    @Test
    void missingEntity_isNotFound_forBothClassifiers() {
        DalEntityNotFoundException failure = new DalEntityNotFoundException(Object.class, 42L);

        assertThat(defaultClassifier.classify(failure)).isEqualTo(DalAuditOutcome.NOT_FOUND);
        assertThat(securityClassifier.classify(failure)).isEqualTo(DalAuditOutcome.NOT_FOUND);
    }

    @Test
    void optimisticLockFailure_isConflict_forBothClassifiers() {
        OptimisticLockingFailureException failure =
            new OptimisticLockingFailureException("Row was updated by another transaction");

        assertThat(defaultClassifier.classify(failure)).isEqualTo(DalAuditOutcome.CONFLICT);
        assertThat(securityClassifier.classify(failure)).isEqualTo(DalAuditOutcome.CONFLICT);
    }
}
