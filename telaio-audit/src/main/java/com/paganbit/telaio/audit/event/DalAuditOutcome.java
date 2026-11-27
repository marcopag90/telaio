package com.paganbit.telaio.audit.event;

/**
 * How an audited DAL operation ended.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public enum DalAuditOutcome {

    /**
     * The operation completed normally.
     */
    SUCCESS,

    /**
     * The attempt was rejected by an authorization check.
     */
    DENIED,

    /**
     * The payload, filter, or sort failed validation.
     */
    VALIDATION,

    /**
     * The target entity does not exist.
     */
    NOT_FOUND,

    /**
     * The entity was modified concurrently.
     */
    CONFLICT,

    /**
     * The operation failed for any other reason.
     */
    ERROR
}
