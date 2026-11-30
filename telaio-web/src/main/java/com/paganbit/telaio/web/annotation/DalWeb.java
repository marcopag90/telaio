package com.paganbit.telaio.web.annotation;

import com.paganbit.telaio.core.adapter.DalOperationType;

import java.lang.annotation.*;

/**
 * Declares the operations a DAL exposes on the REST channel.
 *
 * <p>Without the annotation every operation is exposed. With it, the listed operations are exposed and
 * the others rejected; an empty list takes the DAL off REST. An internal DAL is on no channel, whatever
 * the annotation says.</p>
 *
 * @author Marco Pagan
 * @since 3.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DalWeb {

    /**
     * Returns the operations exposed on REST.
     *
     * @return the exposed operations, every operation by default, or empty to take the DAL off REST
     */
    DalOperationType[] operations() default {
        DalOperationType.CREATE,
        DalOperationType.READ,
        DalOperationType.READ_ONE,
        DalOperationType.UPDATE,
        DalOperationType.DELETE
    };
}
