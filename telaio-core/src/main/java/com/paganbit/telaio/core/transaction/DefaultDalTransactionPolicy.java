package com.paganbit.telaio.core.transaction;

import org.springframework.transaction.support.DefaultTransactionDefinition;

/**
 * Default policy: required propagation, default isolation, and read-only transactions for reads.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DefaultDalTransactionPolicy implements DalTransactionPolicy {

    @Override
    public DefaultTransactionDefinition forCreate() {
        return defaultWriteTransactionDefinition();
    }

    @Override
    public DefaultTransactionDefinition forRead() {
        return defaultReadOnlyTransactionDefinition();
    }

    @Override
    public DefaultTransactionDefinition forReadOne() {
        return defaultReadOnlyTransactionDefinition();
    }

    @Override
    public DefaultTransactionDefinition forUpdate() {
        return defaultWriteTransactionDefinition();
    }

    @Override
    public DefaultTransactionDefinition forDelete() {
        return defaultWriteTransactionDefinition();
    }

    /**
     * Returns the definition of read operations: a read-only transaction.
     *
     * @return a new definition
     */
    protected DefaultTransactionDefinition defaultReadOnlyTransactionDefinition() {
        final var defaultTransactionDefinition = new DefaultTransactionDefinition();
        defaultTransactionDefinition.setReadOnly(true);
        return defaultTransactionDefinition;
    }

    /**
     * Returns the definition of write operations: a read-write transaction.
     *
     * @return a new definition
     */
    protected DefaultTransactionDefinition defaultWriteTransactionDefinition() {
        final var defaultTransactionDefinition = new DefaultTransactionDefinition();
        defaultTransactionDefinition.setReadOnly(false);
        return defaultTransactionDefinition;
    }
}
