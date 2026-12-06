package com.paganbit.telaio.showcase.role;

import org.springframework.security.core.GrantedAuthority;

/**
 * The roles of the showcase users, used as their authorities.
 */
public enum UserRole implements GrantedAuthority {

    /**
     * Most privileged.
     */
    DEVELOPER,
    /**
     * Administrator.
     */
    ADMIN,
    /**
     * Plain user.
     */
    USER;

    @Override
    public String getAuthority() {
        return name();
    }
}
