package com.paganbit.telaio.security.adapter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link PermitAllDalAuthAdapter}: every operation is allowed.
 */
@ExtendWith(MockitoExtension.class)
class PermitAllDalAuthAdapterTest {

    @Mock
    private Authentication mockAuthentication;

    private PermitAllDalAuthAdapter<Long> adapter;

    @BeforeEach
    void setUp() {
        adapter = new PermitAllDalAuthAdapter<>();
    }

    @Test
    void authorizeCreate_isTrue() {
        assertTrue(adapter.authorizeCreate(mockAuthentication));
    }

    @Test
    void authorizeRead_isTrue() {
        assertTrue(adapter.authorizeRead(mockAuthentication));
    }

    @Test
    void authorizeReadOne_isTrue() {
        assertTrue(adapter.authorizeReadOne(mockAuthentication, 1L));
    }

    @Test
    void authorizeUpdate_isTrue() {
        assertTrue(adapter.authorizeUpdate(mockAuthentication, 1L));
    }

    @Test
    void authorizeDelete_isTrue() {
        assertTrue(adapter.authorizeDelete(mockAuthentication, 1L));
    }
}
