package com.paganbit.telaio.rest.client.blocking;

/**
 * The registry of the configured connections, each resolved to a {@link TelaioClient}.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public interface TelaioClientRegistry {

    /**
     * Returns the client of a connection.
     *
     * @param connectionName the name of the connection, as configured under
     *                       {@code telaio.rest-client.connections}
     * @return the client
     * @throws IllegalArgumentException when no such connection is configured
     * @throws IllegalStateException    when the connection has no base URL
     */
    TelaioClient get(String connectionName);
}
