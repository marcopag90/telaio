package com.paganbit.telaio.audit.event.format;

import com.paganbit.telaio.audit.event.DalAuditEvent;
import com.paganbit.telaio.audit.event.DalAuditOutcome;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;

import java.util.Map;
import java.util.TreeMap;

/**
 * {@link DalAuditEventFormatter} that renders each event as one logfmt ({@code key=value}) line.
 *
 * <p>The fields are {@code timestamp} (ISO-8601), {@code dal}, {@code operation}, {@code outcome},
 * {@code principal}, {@code durationMs}, and one {@code arg.<name>} per argument. {@code errorType} and
 * {@code errorMessage} follow when the outcome is not {@link DalAuditOutcome#SUCCESS}, and one
 * {@code mdc.<key>} per context entry, in key order, when MDC inclusion is enabled.</p>
 *
 * <p>An empty value, or one containing a space, {@code =}, a quote, a backslash, or a control character,
 * is quoted and escaped. Control characters other than {@code \n}, {@code \r}, and {@code \t} are
 * replaced by a space. Keys are written verbatim.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class LogfmtDalAuditEventFormatter implements DalAuditEventFormatter {

    private static final char SPACE = ' ';

    private final boolean includeMdc;

    /**
     * Creates the formatter.
     *
     * @param includeMdc whether the MDC entries are appended to each line
     */
    public LogfmtDalAuditEventFormatter(boolean includeMdc) {
        this.includeMdc = includeMdc;
    }

    @Override
    public String format(DalAuditEvent event) {
        StringBuilder line = new StringBuilder();
        append(line, "timestamp", event.timestamp());
        append(line, "dal", event.dalName());
        append(line, "operation", event.operation());
        append(line, "outcome", event.outcome());
        append(line, "principal", event.principal());
        append(line, "durationMs", event.duration().toMillis());
        for (Map.Entry<String, Object> arg : event.arguments().entrySet()) {
            append(line, "arg." + arg.getKey(), arg.getValue());
        }
        if (event.outcome() != DalAuditOutcome.SUCCESS) {
            append(line, "errorType", event.errorType());
            append(line, "errorMessage", event.errorMessage());
        }
        if (includeMdc) {
            Map<String, String> context = MDC.getCopyOfContextMap();
            if (context != null && !context.isEmpty()) {
                for (Map.Entry<String, String> entry : new TreeMap<>(context).entrySet()) {
                    append(line, "mdc." + entry.getKey(), entry.getValue());
                }
            }
        }
        return line.toString();
    }

    private static void append(StringBuilder line, String key, @Nullable Object rawValue) {
        if (!line.isEmpty()) {
            line.append(SPACE);
        }
        line.append(key).append('=').append(renderValue(rawValue));
    }

    private static String renderValue(@Nullable Object rawValue) {
        if (rawValue == null) {
            return "null";
        }
        String value = String.valueOf(rawValue);
        return needsQuoting(value) ? '"' + escape(value) + '"' : value;
    }

    private static boolean needsQuoting(String value) {
        if (value.isEmpty()) {
            return true;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == SPACE || c == '=' || c == '"' || c == '\\' || c < SPACE) {
                return true;
            }
        }
        return false;
    }

    private static String escape(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> escaped.append("\\\\");
                case '"' -> escaped.append("\\\"");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> escaped.append(c < SPACE ? SPACE : c);
            }
        }
        return escaped.toString();
    }
}
