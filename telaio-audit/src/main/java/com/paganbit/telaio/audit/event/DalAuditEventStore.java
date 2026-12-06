package com.paganbit.telaio.audit.event;

/**
 * Persists a {@link DalAuditEvent}.
 *
 * <p>Called synchronously within the audited invocation, after its transaction has completed.
 * Implementations should not throw: an exception is logged by the interceptors and never reaches the
 * business operation.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalAuditEventStore {

    /**
     * Persists an audit event.
     *
     * @param event the event to persist
     */
    void store(DalAuditEvent event);
}
