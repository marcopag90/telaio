package com.paganbit.telaio.audit.event;

import com.paganbit.telaio.core.exception.DalFilterFieldNotReadableException;
import com.paganbit.telaio.core.exception.DalSortFieldNotReadableException;
import org.springframework.security.access.AccessDeniedException;

/**
 * {@link DalAuditOutcomeClassifier} that classifies authorization failures as
 * {@link DalAuditOutcome#DENIED}, and delegates every other failure to
 * {@link DefaultDalAuditOutcomeClassifier}.
 *
 * <p>The authorization failures are {@link AccessDeniedException},
 * {@link DalFilterFieldNotReadableException}, and {@link DalSortFieldNotReadableException}.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class SecurityDalAuditOutcomeClassifier implements DalAuditOutcomeClassifier {

    private final DalAuditOutcomeClassifier fallback = new DefaultDalAuditOutcomeClassifier();

    @Override
    public DalAuditOutcome classify(Throwable failure) {
        return failure instanceof AccessDeniedException
            || failure instanceof DalFilterFieldNotReadableException
            || failure instanceof DalSortFieldNotReadableException
            ? DalAuditOutcome.DENIED
            : fallback.classify(failure);
    }
}
