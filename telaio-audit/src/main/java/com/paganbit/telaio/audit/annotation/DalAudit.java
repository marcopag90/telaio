package com.paganbit.telaio.audit.annotation;

import com.paganbit.telaio.core.adapter.DalOperationType;

import java.lang.annotation.*;

/**
 * Enables auditing of the operations of a DAL.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DalAudit {

    /**
     * Returns the operations to audit.
     *
     * @return the audited operations, or empty for all of them
     */
    DalOperationType[] operations() default {};
}
