package com.paganbit.telaio.core.adapter;

/**
 * Identifies the CRUD operation a {@link com.paganbit.telaio.core.Dal} or {@link DalOperationAdapter}
 * method performs.
 *
 * <p>The two reads are distinct operations: a channel may expose one without the other, and the
 * interception layers treat them separately.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public enum DalOperationType {

    /** Creates an entity from a property map. */
    CREATE,

    /** Reads a page of entities matching a filter. */
    READ,

    /** Reads one entity by identifier. */
    READ_ONE,

    /** Applies a partial update to one entity. */
    UPDATE,

    /** Deletes one entity. */
    DELETE
}
