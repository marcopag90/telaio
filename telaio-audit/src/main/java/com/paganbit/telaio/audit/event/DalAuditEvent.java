package com.paganbit.telaio.audit.event;

import com.paganbit.telaio.core.adapter.DalOperationType;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * An immutable record of one audited DAL operation.
 *
 * <p>The argument values are those supplied to the audited component and may contain sensitive
 * property values.</p>
 *
 * @param timestamp    when the operation started
 * @param dalName      the name of the DAL
 * @param operation    the operation invoked
 * @param principal    the name of the principal, or {@code null} when the invocation is unauthenticated
 * @param arguments    the snapshot of the invocation arguments, keyed by argument role: {@code input},
 *                     {@code id}, {@code patch}, {@code filter}, or {@code pageable}
 * @param outcome      how the operation ended
 * @param errorType    the class name of the failure, or {@code null} on success
 * @param errorMessage the message of the failure, or {@code null} on success
 * @param duration     how long the operation took
 * @author Marco Pagan
 * @since 1.0.0
 */
public record DalAuditEvent(
    Instant timestamp,
    String dalName,
    DalOperationType operation,
    @Nullable String principal,
    Map<String, Object> arguments,
    DalAuditOutcome outcome,
    @Nullable String errorType,
    @Nullable String errorMessage,
    Duration duration
) {
}
