package com.paganbit.telaio.security.exception;

/**
 * Supplies the message of an access denial, per operation.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalAccessDeniedMessageResolver {

    /**
     * Returns the denial message of a create operation.
     *
     * @param dalName the name of the DAL
     * @return the message
     */
    String forCreate(String dalName);

    /**
     * Returns the denial message of a read operation.
     *
     * @param dalName the name of the DAL
     * @return the message
     */
    String forRead(String dalName);

    /**
     * Returns the denial message of a read-one operation.
     *
     * @param dalName the name of the DAL
     * @param id      the entity identifier
     * @return the message
     */
    String forReadOne(String dalName, Object id);

    /**
     * Returns the denial message of an update operation.
     *
     * @param dalName the name of the DAL
     * @param id      the entity identifier
     * @return the message
     */
    String forUpdate(String dalName, Object id);

    /**
     * Returns the denial message of a delete operation.
     *
     * @param dalName the name of the DAL
     * @param id      the entity identifier
     * @return the message
     */
    String forDelete(String dalName, Object id);
}
