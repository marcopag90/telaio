package com.paganbit.telaio.core.adapter;

import org.aopalliance.intercept.MethodInterceptor;
import org.jspecify.annotations.Nullable;
import org.springframework.core.Ordered;

/**
 * Supplies a {@link MethodInterceptor} that applies a cross-cutting concern to a DAL operation adapter.
 *
 * <p>Providers are consulted once per (channel, DAL) chain and applied in {@link Ordered} order,
 * lowest value outermost, inside core's exposure interceptor. The {@code *_PRECEDENCE} constants order
 * the built-in phases and leave room for custom providers; providers sharing an order value are
 * applied in bean definition order. A concern that does not depend on the channel belongs to
 * {@link com.paganbit.telaio.core.interceptor.DalInterceptorProvider} instead.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalAdapterInterceptorProvider extends Ordered {

    /**
     * Order of the exposure phase: core's own {@link DalExposureInterceptor}, always outermost. No
     * provider runs outside it.
     */
    int EXPOSURE_PRECEDENCE = Ordered.HIGHEST_PRECEDENCE;

    /**
     * Order of the audit phase, the outermost cross-cutting phase.
     */
    int AUDIT_PRECEDENCE = Ordered.HIGHEST_PRECEDENCE + 1_000;

    /**
     * Order of the security phase: inside audit, outside the base adapter.
     */
    int SECURITY_PRECEDENCE = Ordered.HIGHEST_PRECEDENCE + 2_000;

    /**
     * Returns the interceptor to weave into the given chain, or {@code null} if this provider has
     * nothing to add to it.
     *
     * @param context the chain being assembled: its DAL, its channel, and the catalog
     * @return the interceptor to apply, or {@code null}
     */
    @Nullable MethodInterceptor getInterceptor(DalAdapterContext context);
}
