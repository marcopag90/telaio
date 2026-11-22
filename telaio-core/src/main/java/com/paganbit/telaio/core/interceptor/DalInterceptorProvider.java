package com.paganbit.telaio.core.interceptor;

import com.paganbit.telaio.core.Dal;
import org.aopalliance.intercept.MethodInterceptor;
import org.jspecify.annotations.Nullable;
import org.springframework.core.Ordered;

/**
 * Supplies a {@link MethodInterceptor} that applies a cross-cutting concern directly to a
 * {@link Dal} bean.
 *
 * <p>Providers are consulted once per {@link Dal} bean and applied in {@link Ordered} order, lowest
 * value outermost; providers sharing an order value are applied in bean definition order. A concern
 * that depends on the channel belongs to
 * {@link com.paganbit.telaio.core.adapter.DalAdapterInterceptorProvider} instead.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalInterceptorProvider extends Ordered {

    /**
     * Order of the audit phase, the outermost.
     */
    int AUDIT_PRECEDENCE = Ordered.HIGHEST_PRECEDENCE + 1_000;

    /**
     * Order of the metrics phase, inside audit.
     */
    int METRICS_PRECEDENCE = AUDIT_PRECEDENCE + 1_000;

    /**
     * Returns the interceptor to weave around the given DAL, or {@code null} if this provider has
     * nothing to add to it.
     *
     * @param context the DAL being processed
     * @return the interceptor to apply, or {@code null}
     */
    @Nullable MethodInterceptor getInterceptor(DalInterceptionContext context);
}
