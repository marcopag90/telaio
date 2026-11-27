package com.paganbit.telaio.audit.event;

/**
 * Classifies the failure of an audited DAL operation into a {@link DalAuditOutcome}.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@FunctionalInterface
public interface DalAuditOutcomeClassifier {

    /**
     * Classifies a failure.
     *
     * @param failure the exception thrown by the audited operation
     * @return the outcome to record
     */
    DalAuditOutcome classify(Throwable failure);
}
