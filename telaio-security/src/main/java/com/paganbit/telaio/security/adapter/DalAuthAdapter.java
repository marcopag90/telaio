package com.paganbit.telaio.security.adapter;

import org.springframework.security.core.Authentication;

/**
 * Authorizes each operation of a DAL for the current principal.
 *
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalAuthAdapter<I> {

    /**
     * Returns whether the principal may create an entity.
     *
     * @param authentication the current authentication
     * @return {@code true} to allow the operation
     */
    boolean authorizeCreate(Authentication authentication);

    /**
     * Returns whether the principal may read entities.
     *
     * @param authentication the current authentication
     * @return {@code true} to allow the operation
     */
    boolean authorizeRead(Authentication authentication);

    /**
     * Returns whether the principal may read the entity with the given identifier.
     *
     * @param authentication the current authentication
     * @param id             the entity identifier
     * @return {@code true} to allow the operation
     */
    boolean authorizeReadOne(Authentication authentication, I id);

    /**
     * Returns whether the principal may update the entity with the given identifier.
     *
     * @param authentication the current authentication
     * @param id             the entity identifier
     * @return {@code true} to allow the operation
     */
    boolean authorizeUpdate(Authentication authentication, I id);

    /**
     * Returns whether the principal may delete the entity with the given identifier.
     *
     * @param authentication the current authentication
     * @param id             the entity identifier
     * @return {@code true} to allow the operation
     */
    boolean authorizeDelete(Authentication authentication, I id);
}
