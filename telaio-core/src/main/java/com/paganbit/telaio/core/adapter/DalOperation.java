package com.paganbit.telaio.core.adapter;

import java.lang.annotation.*;

/**
 * Marks a {@link com.paganbit.telaio.core.Dal} or {@link DalOperationAdapter} method with the
 * {@link DalOperationType} it performs.
 *
 * <p>Resolve it with
 * {@link org.springframework.core.annotation.AnnotationUtils#findAnnotation(java.lang.reflect.Method, Class)},
 * which also finds a declaration on an interface method.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DalOperation {

    /**
     * Returns the operation the annotated method performs.
     *
     * @return the operation type
     */
    DalOperationType value();
}
