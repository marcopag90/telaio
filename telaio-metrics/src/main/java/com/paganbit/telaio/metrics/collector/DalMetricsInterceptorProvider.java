package com.paganbit.telaio.metrics.collector;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.interceptor.DalInterceptionContext;
import com.paganbit.telaio.core.interceptor.DalInterceptorProvider;
import com.paganbit.telaio.metrics.annotation.DalMetrics;
import org.aopalliance.intercept.MethodInterceptor;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.AnnotationUtils;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Contributes the {@link DalMetricsInterceptor} of each DAL, at
 * {@link DalInterceptorProvider#METRICS_PRECEDENCE}.
 *
 * <p>A DAL annotated with {@code @DalMetrics(enabled = false)} is skipped. Without recorders, no
 * interceptor is contributed.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalMetricsInterceptorProvider implements DalInterceptorProvider {

    private final List<DalMetricsRecorder> recorders;

    /**
     * Creates the provider.
     *
     * @param recorders the recorders of each measurement
     */
    public DalMetricsInterceptorProvider(List<DalMetricsRecorder> recorders) {
        this.recorders = recorders;
    }

    @Override
    public @Nullable MethodInterceptor getInterceptor(@NonNull DalInterceptionContext context) {
        if (recorders.isEmpty()) {
            return null;
        }
        DalMetrics definition = AnnotationUtils.findAnnotation(context.dalBeanClass(), DalMetrics.class);
        if (definition != null && !definition.enabled()) {
            return null;
        }
        return new DalMetricsInterceptor(context.dalName(), measuredOperations(definition), recorders);
    }

    @Override
    public int getOrder() {
        return METRICS_PRECEDENCE;
    }

    /**
     * Returns the operations measured under an annotation: all of them without one, or when it names none.
     *
     * @param definition the annotation of the DAL, or {@code null}
     * @return the measured operations
     */
    Set<DalOperationType> measuredOperations(@Nullable DalMetrics definition) {
        return definition == null || definition.operations().length == 0
            ? EnumSet.allOf(DalOperationType.class)
            : EnumSet.copyOf(List.of(definition.operations()));
    }
}
