package com.paganbit.telaio.web.annotation;

import com.paganbit.telaio.web.DalRestApiV1;

import java.lang.annotation.*;

/**
 * Marks the handler parameter receiving the entity identifier of the path, decoded to the identifier type
 * of the DAL.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DalId {

    /**
     * Returns the name of the path variable holding the id.
     *
     * @return the variable name, {@code id} by default
     */
    String value() default DalRestApiV1.PATH_VARIABLE_ID;
}
