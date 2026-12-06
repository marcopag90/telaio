package com.paganbit.telaio.audit.event.format;

import com.paganbit.telaio.audit.event.DalAuditEvent;

/**
 * Renders a {@link DalAuditEvent} as one log line.
 *
 * <p>Implementations must return a single line, must not throw for any event content, and must be
 * thread-safe.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@FunctionalInterface
public interface DalAuditEventFormatter {

    /**
     * Formats an event.
     *
     * @param event the event to render
     * @return the line to log
     */
    String format(DalAuditEvent event);
}
