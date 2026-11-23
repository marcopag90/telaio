package com.paganbit.telaio.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link DalSecurityContextHelper}: the authentication and the request attributes of the current
 * thread, or null when absent.
 */
@ExtendWith(SpringExtension.class)
class DalSecurityContextHelperTest {

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void getCurrentAuthentication_withAuthenticationInContext_returnsIt() {
        Authentication expectedAuth = new TestingAuthenticationToken("user", "pass", "ROLE_USER");
        SecurityContextHolder.getContext().setAuthentication(expectedAuth);

        assertEquals(expectedAuth, DalSecurityContextHelper.getCurrentAuthentication());
    }

    @Test
    void getCurrentAuthentication_withoutAuthentication_returnsNull() {
        assertNull(DalSecurityContextHelper.getCurrentAuthentication());
    }

    @Test
    void getCurrentRequestAttributes_withRequestBound_returnsThem() {
        RequestAttributes mockAttributes = mock(RequestAttributes.class);
        RequestContextHolder.setRequestAttributes(mockAttributes);

        assertEquals(mockAttributes, DalSecurityContextHelper.getCurrentRequestAttributes());
    }

    @Test
    void getCurrentRequestAttributes_withoutRequest_returnsNull() {
        assertNull(DalSecurityContextHelper.getCurrentRequestAttributes());
    }
}
