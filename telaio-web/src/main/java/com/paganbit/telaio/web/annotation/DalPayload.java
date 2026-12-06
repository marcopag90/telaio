package com.paganbit.telaio.web.annotation;

import java.lang.annotation.*;

/**
 * Marks the handler parameter receiving the JSON object of the request body as a map, with every number
 * written with a decimal point or an exponent as a {@link java.math.BigDecimal}.
 *
 * @author Marco Pagan
 * @since 3.0.0
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DalPayload {
}
