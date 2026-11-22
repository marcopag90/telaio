package com.paganbit.telaio.core.annotation;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.registry.DalRegistry;
import org.springframework.core.annotation.AliasFor;
import org.springframework.stereotype.Service;

import java.lang.annotation.*;

/**
 * Declares a {@link Dal} bean, registered with the {@link DalRegistry} under the given name.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Service
public @interface DalService {

    /**
     * Returns the registration name of the DAL.
     *
     * @return the name, unique within the application context
     */
    @AliasFor(annotation = Service.class, attribute = "value")
    String name();

    /**
     * Returns whether the DAL is exposed on no channel.
     *
     * @return {@code true} for a DAL reachable only in-process
     */
    boolean internal() default false;
}
