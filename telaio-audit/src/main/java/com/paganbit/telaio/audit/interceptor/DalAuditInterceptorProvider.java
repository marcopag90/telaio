package com.paganbit.telaio.audit.interceptor;

import com.paganbit.telaio.audit.annotation.DalAudit;
import com.paganbit.telaio.audit.event.DalAuditEventStore;
import com.paganbit.telaio.audit.event.DalAuditOutcomeClassifier;
import com.paganbit.telaio.audit.principal.DalAuditPrincipalResolver;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.interceptor.DalInterceptionContext;
import com.paganbit.telaio.core.interceptor.DalInterceptorProvider;
import com.turkraft.springfilter.converter.FilterStringConverter;
import org.aopalliance.intercept.MethodInterceptor;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.AnnotationUtils;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Contributes the {@link DalAuditInterceptor} of each DAL annotated with {@link DalAudit}, at
 * {@link DalInterceptorProvider#AUDIT_PRECEDENCE}.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalAuditInterceptorProvider implements DalInterceptorProvider {

    private final DalAuditEventStore store;
    private final DalAuditPrincipalResolver principalResolver;
    private final DalAuditOutcomeClassifier outcomeClassifier;
    private final @Nullable FilterStringConverter filterStringConverter;
    private final Clock clock;

    /**
     * Creates the provider.
     *
     * @param store                 the store of the events
     * @param principalResolver     the resolver of the principal recorded on each event
     * @param outcomeClassifier     the classifier of the failures
     * @param filterStringConverter the converter rendering filters, or {@code null} for none
     * @param clock                 the clock of the event timestamps
     */
    public DalAuditInterceptorProvider(
        DalAuditEventStore store,
        DalAuditPrincipalResolver principalResolver,
        DalAuditOutcomeClassifier outcomeClassifier,
        @Nullable FilterStringConverter filterStringConverter,
        Clock clock
    ) {
        this.store = store;
        this.principalResolver = principalResolver;
        this.outcomeClassifier = outcomeClassifier;
        this.filterStringConverter = filterStringConverter;
        this.clock = clock;
    }

    @Override
    public @Nullable MethodInterceptor getInterceptor(DalInterceptionContext context) {
        DalAudit definition = AnnotationUtils.findAnnotation(context.dalBeanClass(), DalAudit.class);
        if (definition == null) {
            return null;
        }
        return new DalAuditInterceptor(
            context.dalName(),
            auditedOperations(definition),
            store,
            principalResolver,
            outcomeClassifier,
            filterStringConverter,
            clock
        );
    }

    @Override
    public int getOrder() {
        return AUDIT_PRECEDENCE;
    }

    /**
     * Returns the operations audited under an annotation: all of them when it names none.
     *
     * @param definition the annotation of the DAL
     * @return the audited operations
     */
    static Set<DalOperationType> auditedOperations(DalAudit definition) {
        return definition.operations().length == 0
            ? EnumSet.allOf(DalOperationType.class)
            : EnumSet.copyOf(List.of(definition.operations()));
    }
}
