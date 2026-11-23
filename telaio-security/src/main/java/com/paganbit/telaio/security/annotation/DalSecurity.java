package com.paganbit.telaio.security.annotation;

import com.paganbit.telaio.security.adapter.DalAuthAdapter;
import com.paganbit.telaio.security.adapter.DalRbacAdapter;
import com.paganbit.telaio.security.adapter.DenyAllDalAuthAdapter;
import com.paganbit.telaio.security.adapter.NoopDalRbacAdapter;

import java.lang.annotation.*;

/**
 * Declares the authorization and RBAC adapters of a DAL.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DalSecurity {

    /**
     * Returns the class of the authorization adapter bean.
     *
     * @return the adapter class
     */
    Class<? extends DalAuthAdapter> authAdapterClass() default DenyAllDalAuthAdapter.class;

    /**
     * Returns the class of the RBAC adapter bean.
     *
     * @return the adapter class
     */
    Class<? extends DalRbacAdapter> rbacAdapterClass() default NoopDalRbacAdapter.class;
}
