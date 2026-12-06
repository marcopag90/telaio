package com.paganbit.telaio.audit.event;

import com.paganbit.telaio.audit.event.format.DalAuditEventFormatter;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@link DalAuditEventStore} that writes each event to the application log as one line.
 *
 * <p>Successful operations are logged at {@code INFO}, the others at {@code WARN}. A failing formatter
 * is replaced by a fallback line that names the DAL, the operation, and the outcome.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class LoggingDalAuditEventStore implements DalAuditEventStore {

    private final Logger log;
    private final DalAuditEventFormatter formatter;

    /**
     * Creates the store.
     *
     * @param formatter the formatter of each event
     * @param category  the logger category the events are emitted under
     */
    public LoggingDalAuditEventStore(DalAuditEventFormatter formatter, String category) {
        this.formatter = formatter;
        this.log = LoggerFactory.getLogger(category);
    }

    @Override
    public void store(DalAuditEvent event) {
        if (event.outcome() == DalAuditOutcome.SUCCESS) {
            if (log.isInfoEnabled()) {
                String line = formatSafely(event);
                if (line != null) {
                    log.info(line);
                }
            }
        } else if (log.isWarnEnabled()) {
            String line = formatSafely(event);
            if (line != null) {
                log.warn(line);
            }
        }
    }

    private @Nullable String formatSafely(DalAuditEvent event) {
        try {
            return formatter.format(event);
        } catch (Exception e) {
            log.warn("dal={} operation={} outcome={} [audit formatting failed: {}]",
                event.dalName(), event.operation(), event.outcome(), e.toString());
            return null;
        }
    }
}
