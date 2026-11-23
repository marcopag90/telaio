package com.paganbit.telaio.security.adapter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Unit tests for {@link DenyAllDalAuthAdapter}: every operation is denied.
 */
@ExtendWith(MockitoExtension.class)
class DenyAllDalAuthAdapterTest {

    @Mock
    private Authentication mockAuthentication;

    private DenyAllDalAuthAdapter<Long> adapter;

    @BeforeEach
    void setUp() {
        adapter = new DenyAllDalAuthAdapter<>();
    }

    @Test
    void authorizeCreate_isFalse() {
        assertFalse(adapter.authorizeCreate(mockAuthentication));
    }

    @Test
    void authorizeRead_isFalse() {
        assertFalse(adapter.authorizeRead(mockAuthentication));
    }

    @Test
    void authorizeReadOne_isFalse() {
        assertFalse(adapter.authorizeReadOne(mockAuthentication, 1L));
    }

    @Test
    void authorizeUpdate_isFalse() {
        assertFalse(adapter.authorizeUpdate(mockAuthentication, 1L));
    }

    @Test
    void authorizeDelete_isFalse() {
        assertFalse(adapter.authorizeDelete(mockAuthentication, 1L));
    }
}
