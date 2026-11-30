package com.paganbit.telaio.core.exception;

/**
 * Thrown when no DAL is registered under the requested name.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalNotFoundException extends DalRegistryException {

    /**
     * Creates the exception.
     *
     * @param name the name of the DAL that matched no registration
     */
    public DalNotFoundException(String name) {
        super("DAL service not found: %s".formatted(name));
    }
}
