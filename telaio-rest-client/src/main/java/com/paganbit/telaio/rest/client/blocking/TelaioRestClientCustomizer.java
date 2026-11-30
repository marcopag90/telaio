package com.paganbit.telaio.rest.client.blocking;

import org.springframework.web.client.RestClient;

/**
 * Customizes the {@link RestClient.Builder} of a connection before its client is built.
 *
 * <p>Every bean of this type runs on every connection, in {@code @Order} order.</p>
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
@FunctionalInterface
public interface TelaioRestClientCustomizer {

    /**
     * Customizes the builder of a connection.
     *
     * @param connectionName the name of the connection
     * @param builder        the builder of its client
     */
    void customize(String connectionName, RestClient.Builder builder);
}
