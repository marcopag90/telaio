package com.paganbit.telaio.metrics.store.jdbc;

import com.paganbit.telaio.metrics.autoconfigure.TelaioMetricsProperties;
import org.springframework.boot.jdbc.init.DataSourceScriptDatabaseInitializer;
import org.springframework.boot.jdbc.init.PlatformPlaceholderDatabaseDriverResolver;
import org.springframework.boot.sql.init.DatabaseInitializationMode;
import org.springframework.boot.sql.init.DatabaseInitializationSettings;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * Creates the metrics table from the {@code schema-<platform>.sql} script of the database platform.
 *
 * <p>The platform is the configured one, or is detected from the {@link DataSource}. The
 * {@code @@table_name@@} placeholder of the script is replaced with the configured table name.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class JdbcDalMetricsSchemaInitializer extends DataSourceScriptDatabaseInitializer {

    private static final String SCHEMA_LOCATION =
        "classpath:com/paganbit/telaio/metrics/store/jdbc/schema-@@platform@@.sql";

    /**
     * The placeholder of the table name in the shipped scripts.
     */
    private static final String TABLE_NAME_PLACEHOLDER = "@@table_name@@";

    private final String tableName;

    /**
     * Creates the initializer.
     *
     * @param dataSource the DataSource of the metrics table
     * @param jdbc       the JDBC settings
     */
    public JdbcDalMetricsSchemaInitializer(
        DataSource dataSource,
        TelaioMetricsProperties.Jdbc jdbc
    ) {
        super(dataSource, settings(dataSource, jdbc));
        this.tableName = jdbc.getTableName();
    }

    /**
     * Replaces the table-name placeholder in each script, then runs them.
     *
     * @param scripts the scripts to run
     */
    @Override
    protected void runScripts(Scripts scripts) {
        Charset encoding = scripts.getEncoding() != null ? scripts.getEncoding() : StandardCharsets.UTF_8;
        List<Resource> substituted = StreamSupport.stream(scripts.spliterator(), false)
            .map(script -> substitute(script, encoding))
            .toList();
        Scripts resolved = new Scripts(substituted)
            .continueOnError(scripts.isContinueOnError())
            .separator(scripts.getSeparator());
        if (scripts.getEncoding() != null) {
            resolved.encoding(scripts.getEncoding());
        }
        super.runScripts(resolved);
    }

    private Resource substitute(Resource script, Charset encoding) {
        try {
            String content = script.getContentAsString(encoding).replace(TABLE_NAME_PLACEHOLDER, tableName);
            return new ByteArrayResource(content.getBytes(encoding), script.getDescription());
        } catch (IOException ex) {
            throw new UncheckedIOException(
                "Failed to read Telaio metrics schema script: " + script.getDescription(), ex);
        }
    }

    private static DatabaseInitializationSettings settings(
        DataSource dataSource,
        TelaioMetricsProperties.Jdbc jdbc
    ) {
        List<String> schemaLocations = resolveSchemaLocations(dataSource, jdbc.getPlatform());

        final var settings = new DatabaseInitializationSettings();
        settings.setSchemaLocations(schemaLocations);
        settings.setMode(toMode(jdbc.getInitializeSchema()));
        settings.setContinueOnError(false);
        boolean isOracle = schemaLocations.stream().anyMatch(loc -> loc.contains("schema-oracle.sql"));
        if (isOracle) {
            settings.setSeparator("/");
        }
        return settings;
    }

    private static List<String> resolveSchemaLocations(DataSource dataSource, String platform) {
        final var resolver = new PlatformPlaceholderDatabaseDriverResolver();
        if (StringUtils.hasText(platform)) {
            return resolver.resolveAll(platform, SCHEMA_LOCATION);
        }
        return resolver.resolveAll(dataSource, SCHEMA_LOCATION);
    }

    private static DatabaseInitializationMode toMode(
        TelaioMetricsProperties.Jdbc.SchemaInitialization initialization
    ) {
        return switch (initialization) {
            case ALWAYS -> DatabaseInitializationMode.ALWAYS;
            case EMBEDDED -> DatabaseInitializationMode.EMBEDDED;
            case NEVER -> DatabaseInitializationMode.NEVER;
        };
    }
}
