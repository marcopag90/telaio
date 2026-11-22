package com.paganbit.telaio.core.exception;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.channel.DalChannel;

/**
 * Thrown when a call reaches a DAL operation that is not exposed on the channel it arrived through.
 *
 * @author Marco Pagan
 * @since 3.0.0
 */
public class DalOperationNotExposedException extends RuntimeException {

    private final String dalName;
    private final DalOperationType operation;
    private final DalChannel channel;

    /**
     * Creates the exception.
     *
     * @param dalName   the registration name of the DAL
     * @param operation the operation that was attempted
     * @param channel   the channel the call arrived through
     */
    public DalOperationNotExposedException(String dalName, DalOperationType operation, DalChannel channel) {
        super("Operation %s of DAL '%s' is not exposed on channel '%s'".formatted(operation, dalName, channel));
        this.dalName = dalName;
        this.operation = operation;
        this.channel = channel;
    }

    /**
     * Returns the registration name of the DAL.
     *
     * @return the DAL name
     */
    public String dalName() {
        return dalName;
    }

    /**
     * Returns the operation that was attempted.
     *
     * @return the operation
     */
    public DalOperationType operation() {
        return operation;
    }

    /**
     * Returns the channel the call arrived through.
     *
     * @return the channel
     */
    public DalChannel channel() {
        return channel;
    }
}
