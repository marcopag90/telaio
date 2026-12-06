package com.paganbit.telaio.audit.interceptor;

import com.paganbit.telaio.audit.annotation.DalAudit;
import com.paganbit.telaio.audit.event.DalAuditEventStore;
import com.paganbit.telaio.audit.event.DalAuditOutcomeClassifier;
import com.paganbit.telaio.audit.principal.DalAuditPrincipalResolver;
import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.adapter.DalAdapterContext;
import com.paganbit.telaio.core.adapter.DalAdapterInterceptorProvider;
import com.paganbit.telaio.core.channel.DalChannel;
import com.paganbit.telaio.core.registry.DalDefinitionEntry;
import com.paganbit.telaio.core.registry.DalManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DalAuditDeniedInterceptorProvider}: the DALs intercepted and the order.
 */
@ExtendWith(MockitoExtension.class)
class DalAuditDeniedInterceptorProviderTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);

    @Mock
    private DalAuditEventStore store;
    @Mock
    private DalAuditPrincipalResolver principalResolver;
    @Mock
    private DalAuditOutcomeClassifier outcomeClassifier;
    @Mock
    private DalManager dalManager;

    private DalAuditDeniedInterceptorProvider provider;

    @BeforeEach
    void setUp() {
        provider = new DalAuditDeniedInterceptorProvider(
            store, principalResolver, outcomeClassifier, null, FIXED_CLOCK);
    }

    @Test
    void dalWithoutDalAudit_isNotIntercepted() {
        assertThat(provider.getInterceptor(context(NotAudited.class))).isNull();
    }

    @Test
    void dalWithDalAudit_isIntercepted() {
        assertThat(provider.getInterceptor(context(Audited.class)))
            .isInstanceOf(DalAuditDeniedInterceptor.class);
    }

    @Test
    void order_placesAuditOutsideSecurity() {
        assertThat(provider.getOrder()).isEqualTo(DalAdapterInterceptorProvider.AUDIT_PRECEDENCE);
        assertThat(provider.getOrder()).isLessThan(DalAdapterInterceptorProvider.SECURITY_PRECEDENCE);
    }

    private DalAdapterContext context(Class<? extends Dal<?, ?>> dalBeanClass) {
        return DalAdapterContext.of(new DalDefinitionEntry("testDal", dalBeanClass), DalChannel.of("test"), dalManager);
    }

    @DalAudit
    abstract static class Audited implements Dal<Object, Long> {
    }

    abstract static class NotAudited implements Dal<Object, Long> {
    }
}
