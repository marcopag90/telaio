package com.paganbit.telaio.core.version;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TelaioVersionProvider}: the version comes from the build-filtered classpath
 * resource, never from the placeholder or the {@code unknown} fallback.
 */
class TelaioVersionProviderTest {

    private final TelaioVersionProvider versionProvider = new TelaioVersionProvider();

    @Test
    void getVersion_returnsTheBuildFilteredVersion() {
        // mvn processes (filters) the resource into the test classpath, so the placeholder is gone.
        final var version = versionProvider.getVersion();
        assertThat(version)
            .isNotBlank()
            .isNotEqualTo(TelaioVersionProvider.UNKNOWN_VERSION)
            .doesNotStartWith("@");
    }
}
