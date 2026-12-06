package com.paganbit.telaio.audit.autoconfigure;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties of telaio-audit, bound to the {@code telaio.audit} prefix.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@ConfigurationProperties("telaio.audit")
@Validated
public class TelaioAuditProperties {

    @Valid
    private final Logging logging = new Logging();

    /**
     * Returns the settings of the logging event store.
     *
     * @return the logging settings
     */
    public Logging getLogging() {
        return logging;
    }

    /**
     * Settings of the {@link com.paganbit.telaio.audit.event.LoggingDalAuditEventStore}.
     */
    public static class Logging {

        /**
         * The serialization format of each event.
         */
        @NotNull
        private Format format = Format.TEXT;

        /**
         * The logger category the events are emitted under.
         */
        @NotBlank
        private String category = "com.paganbit.telaio.audit.AUDIT";

        /**
         * Whether the current MDC is copied onto each event.
         */
        private boolean includeMdc = true;

        /**
         * Returns the serialization format of each event.
         *
         * @return the format, {@link Format#TEXT} by default
         */
        public Format getFormat() {
            return format;
        }

        /**
         * Sets the serialization format of each event.
         *
         * @param format the format
         */
        public void setFormat(Format format) {
            this.format = format;
        }

        /**
         * Returns the logger category the events are emitted under.
         *
         * @return the category, {@code com.paganbit.telaio.audit.AUDIT} by default
         */
        public String getCategory() {
            return category;
        }

        /**
         * Sets the logger category the events are emitted under.
         *
         * @param category the category
         */
        public void setCategory(String category) {
            this.category = category;
        }

        /**
         * Returns whether the current MDC is copied onto each event.
         *
         * @return {@code true} to copy the MDC, the default
         */
        public boolean isIncludeMdc() {
            return includeMdc;
        }

        /**
         * Sets whether the current MDC is copied onto each event.
         *
         * @param includeMdc {@code true} to copy the MDC
         */
        public void setIncludeMdc(boolean includeMdc) {
            this.includeMdc = includeMdc;
        }
    }

    /**
     * The serialization format of the logging event store.
     */
    public enum Format {

        /**
         * One logfmt ({@code key=value}) line per event.
         */
        TEXT,

        /**
         * One JSON object per event (JSON Lines).
         */
        JSON
    }
}
