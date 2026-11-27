package com.paganbit.telaio.audit.principal;

import org.jspecify.annotations.Nullable;

/**
 * Resolves the principal recorded on audit events.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@FunctionalInterface
public interface DalAuditPrincipalResolver {

    /**
     * Returns the name of the principal of the current operation.
     *
     * @return the principal name, or {@code null} when the operation is unauthenticated
     */
    @Nullable String resolvePrincipal();
}
