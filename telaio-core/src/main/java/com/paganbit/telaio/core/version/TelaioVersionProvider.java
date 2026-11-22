package com.paganbit.telaio.core.version;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.io.IOException;

/**
 * Resolves the version of the Telaio library.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class TelaioVersionProvider {

    static final String VERSION_RESOURCE = "com/paganbit/telaio/core/telaio-version.properties";
    static final String VERSION_KEY = "telaio.version";
    static final String UNKNOWN_VERSION = "unknown";

    private final String version;

    /**
     * Creates the provider.
     */
    public TelaioVersionProvider() {
        this.version = resolveVersion();
    }

    /**
     * Returns the Telaio library version.
     *
     * @return the version, or {@value #UNKNOWN_VERSION} when it cannot be determined
     */
    public String getVersion() {
        return version;
    }

    /**
     * Reads the version from the build-filtered classpath resource; {@value #UNKNOWN_VERSION} when the
     * resource is missing or still holds the unfiltered placeholder.
     */
    private static String resolveVersion() {
        try {
            final var props = PropertiesLoaderUtils.loadProperties(new ClassPathResource(VERSION_RESOURCE));
            final var version = props.getProperty(VERSION_KEY);
            return version != null && !version.isBlank() && !version.startsWith("@")
                ? version
                : UNKNOWN_VERSION;
        } catch (IOException unavailable) {
            return UNKNOWN_VERSION;
        }
    }
}
