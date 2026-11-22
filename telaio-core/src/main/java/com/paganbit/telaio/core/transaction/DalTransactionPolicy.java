package com.paganbit.telaio.core.transaction;

import org.springframework.transaction.support.DefaultTransactionDefinition;

/**
 * Supplies the transaction definition of each DAL operation type.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalTransactionPolicy {

    /**
     * Returns the transaction definition of create operations.
     *
     * @return the definition
     */
    DefaultTransactionDefinition forCreate();

    /**
     * Returns the transaction definition of read operations.
     *
     * @return the definition
     */
    DefaultTransactionDefinition forRead();

    /**
     * Returns the transaction definition of read-one operations.
     *
     * @return the definition
     */
    DefaultTransactionDefinition forReadOne();

    /**
     * Returns the transaction definition of update operations.
     *
     * @return the definition
     */
    DefaultTransactionDefinition forUpdate();

    /**
     * Returns the transaction definition of delete operations.
     *
     * @return the definition
     */
    DefaultTransactionDefinition forDelete();
}
