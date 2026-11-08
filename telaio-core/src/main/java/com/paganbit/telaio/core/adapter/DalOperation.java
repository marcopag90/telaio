package com.paganbit.telaio.core.adapter;

import java.lang.annotation.*;

/**
 * Marks a {@link com.paganbit.telaio.core.Dal} or {@link DalOperationAdapter} method with the
 * {@link DalOperationType} it performs.
 *
 * <p>Interceptors read it to apply a cross-cutting concern per operation without relying on method
 * names. An interceptor should resolve it with
 * {@link org.springframework.core.annotation.AnnotationUtils#findAnnotation(java.lang.reflect.Method, Class)},
 * so that a declaration on an interface method is also found through a concrete implementation.</p>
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
