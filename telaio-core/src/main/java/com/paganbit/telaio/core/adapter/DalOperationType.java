package com.paganbit.telaio.core.adapter;

/**
 * Identifies the CRUD operation a {@link com.paganbit.telaio.core.Dal} or {@link DalOperationAdapter}
 * method performs.
 *
 * <p>{@link #READ} and {@link #READ_ONE} are distinct operations: a channel may expose one without the
 * other.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public enum DalOperationType {

    /** Creates an entity. */
    CREATE,

    /** Reads many entities. */
    READ,

    /** Reads one entity. */
    READ_ONE,

    /** Updates an entity. */
    UPDATE,

    /** Deletes an entity. */
    DELETE
}
