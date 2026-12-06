package com.paganbit.telaio.audit.principal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests for {@link NoopDalAuditPrincipalResolver}: no principal is resolved.
 */
class NoopDalAuditPrincipalResolverTest {

    @Test
    void resolvePrincipal_returnsNull() {
        NoopDalAuditPrincipalResolver resolver = new NoopDalAuditPrincipalResolver();
        assertNull(resolver.resolvePrincipal());
    }
}