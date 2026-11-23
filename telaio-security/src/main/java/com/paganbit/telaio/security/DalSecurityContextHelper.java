package com.paganbit.telaio.security;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Null-safe accessors to the thread-bound Spring Security and web request context.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public final class DalSecurityContextHelper {

    private DalSecurityContextHelper() {

    }

    /**
     * Returns the current {@link Authentication}.
     *
     * @return the authentication, or {@code null} when the current thread has none
     */
    public static @Nullable Authentication getCurrentAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    /**
     * Returns the current {@link RequestAttributes}.
     *
     * @return the request attributes, or {@code null} when no web request is bound to the current thread
     */
    public static @Nullable RequestAttributes getCurrentRequestAttributes() {
        return RequestContextHolder.getRequestAttributes();
    }
}
