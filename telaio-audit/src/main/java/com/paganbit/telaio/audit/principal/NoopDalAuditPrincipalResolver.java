package com.paganbit.telaio.audit.principal;

import org.jspecify.annotations.Nullable;

/**
 * {@link DalAuditPrincipalResolver} that resolves no principal.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class NoopDalAuditPrincipalResolver implements DalAuditPrincipalResolver {

    @Override
    public @Nullable String resolvePrincipal() {
        return null;
    }
}
