package com.paganbit.telaio.rest.client.config;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuration properties of the Telaio REST client, bound to the {@code telaio.rest-client} prefix: one
 * named connection per remote application.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
// Not @Validated: Bean Validation constraints would make Spring Boot bootstrap a validator whenever the
// jakarta.validation API is on the classpath, and crash the context without a provider. A missing base-url
// fails with a descriptive message when the connection is first resolved.
@ConfigurationProperties(TelaioRestClientProperties.PREFIX)
public class TelaioRestClientProperties {

    /**
     * The configuration prefix.
     */
    public static final String PREFIX = "telaio.rest-client";

    /**
     * The name of the connection backing the primary {@code TelaioClient} bean, when present.
     */
    public static final String DEFAULT_CONNECTION_NAME = "default";

    /**
     * The connections, keyed by name.
     */
    private final Map<String, Connection> connections = new LinkedHashMap<>();

    /**
     * Returns the connections, keyed by name.
     *
     * @return the connections
     */
    public Map<String, Connection> getConnections() {
        return connections;
    }

    /**
     * The settings of one remote application.
     *
     * @since 1.1.0
     */
    public static class Connection {

        /**
         * The base URL of the remote application; required.
         */
        private @Nullable String baseUrl;

        /**
         * The headers sent with every request of the connection.
         */
        private final Map<String, List<String>> defaultHeaders = new LinkedHashMap<>();

        /**
         * Returns the base URL of the remote application.
         *
         * @return the base URL, or {@code null} when not configured
         */
        public @Nullable String getBaseUrl() {
            return baseUrl;
        }

        /**
         * Sets the base URL of the remote application.
         *
         * @param baseUrl the base URL
         */
        public void setBaseUrl(@Nullable String baseUrl) {
            this.baseUrl = baseUrl;
        }

        /**
         * Returns the headers sent with every request of the connection.
         *
         * @return the headers, keyed by name
         */
        public Map<String, List<String>> getDefaultHeaders() {
            return defaultHeaders;
        }
    }
}
