package com.paganbit.telaio.audit.event.format;

import com.paganbit.telaio.audit.event.DalAuditEvent;
import com.paganbit.telaio.audit.event.DalAuditOutcome;
import org.slf4j.MDC;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * {@link DalAuditEventFormatter} that renders each event as one JSON object (JSON Lines).
 *
 * <p>The fields are {@code timestamp}, {@code event} (always {@code dal.audit}), {@code dal},
 * {@code operation}, {@code outcome}, {@code principal} (nullable), {@code durationMs} (a number), and
 * {@code args} (an object with string values). {@code errorType} and {@code errorMessage} are present
 * when the outcome is not {@link DalAuditOutcome#SUCCESS}. {@code mdc} is present when MDC inclusion is
 * enabled and the context is not empty.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class JsonDalAuditEventFormatter implements DalAuditEventFormatter {

    private static final String EVENT_TYPE = "dal.audit";

    private final ObjectMapper mapper;
    private final boolean includeMdc;

    /**
     * Creates a formatter that serializes with a dedicated {@link ObjectMapper}.
     *
     * @param includeMdc whether the MDC entries are written to each object
     */
    public JsonDalAuditEventFormatter(boolean includeMdc) {
        this(defaultMapper(), includeMdc);
    }

    /**
     * Creates a formatter that serializes with the given {@link ObjectMapper}.
     *
     * @param mapper     the mapper that serializes each object
     * @param includeMdc whether the MDC entries are written to each object
     */
    public JsonDalAuditEventFormatter(ObjectMapper mapper, boolean includeMdc) {
        this.mapper = mapper;
        this.includeMdc = includeMdc;
    }

    @Override
    public String format(DalAuditEvent event) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("timestamp", event.timestamp().toString());
        json.put("event", EVENT_TYPE);
        json.put("dal", event.dalName());
        json.put("operation", String.valueOf(event.operation()));
        json.put("outcome", String.valueOf(event.outcome()));
        json.put("principal", event.principal());
        json.put("durationMs", event.duration().toMillis());
        json.put("args", renderArguments(event.arguments()));
        if (event.outcome() != DalAuditOutcome.SUCCESS) {
            json.put("errorType", event.errorType());
            json.put("errorMessage", event.errorMessage());
        }
        if (includeMdc) {
            Map<String, String> context = MDC.getCopyOfContextMap();
            if (context != null && !context.isEmpty()) {
                json.put("mdc", new TreeMap<>(context));
            }
        }
        return mapper.writeValueAsString(json);
    }

    private static Map<String, String> renderArguments(Map<String, Object> arguments) {
        Map<String, String> rendered = new LinkedHashMap<>();
        for (Map.Entry<String, Object> arg : arguments.entrySet()) {
            rendered.put(arg.getKey(), String.valueOf(arg.getValue()));
        }
        return rendered;
    }

    private static ObjectMapper defaultMapper() {
        return JsonMapper.builder()
            .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .build();
    }
}
