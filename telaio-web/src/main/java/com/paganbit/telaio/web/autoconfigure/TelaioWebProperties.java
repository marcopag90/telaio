package com.paganbit.telaio.web.autoconfigure;

import jakarta.validation.Valid;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties of telaio-web, bound to the {@code telaio.web} prefix.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@ConfigurationProperties("telaio.web")
@Validated
public class TelaioWebProperties {

    @Valid
    private final OpenApi openapi = new OpenApi();

    /**
     * Returns the settings of the {@code TELAIO} OpenAPI group.
     *
     * @return the OpenAPI settings
     */
    public OpenApi getOpenapi() {
        return openapi;
    }

    /**
     * Settings of the {@code TELAIO} OpenAPI group.
     */
    public static class OpenApi {

        /**
         * Whether the {@code TELAIO} OpenAPI group is registered; off by default. With the group, springdoc
         * is in grouped mode, and the application must declare its own groups to keep its endpoints
         * documented.
         */
        private boolean enabled = false;

        /**
         * Returns whether the {@code TELAIO} OpenAPI group is registered.
         *
         * @return {@code true} to register the group, {@code false} by default
         */
        public boolean isEnabled() {
            return enabled;
        }

        /**
         * Sets whether the {@code TELAIO} OpenAPI group is registered.
         *
         * @param enabled {@code true} to register the group
         */
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }
}
