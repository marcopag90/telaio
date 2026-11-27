package com.paganbit.telaio.audit.event;

import com.paganbit.telaio.core.exception.DalFailureKind;

/**
 * {@link DalAuditOutcomeClassifier} that maps the {@link DalFailureKind} of the failure to the outcome.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DefaultDalAuditOutcomeClassifier implements DalAuditOutcomeClassifier {

    @Override
    public DalAuditOutcome classify(Throwable failure) {
        return switch (DalFailureKind.of(failure)) {
            case VALIDATION -> DalAuditOutcome.VALIDATION;
            case NOT_FOUND -> DalAuditOutcome.NOT_FOUND;
            case CONFLICT -> DalAuditOutcome.CONFLICT;
            case SERVER_ERROR -> DalAuditOutcome.ERROR;
        };
    }
}
