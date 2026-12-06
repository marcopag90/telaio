package com.paganbit.telaio.security.exception;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DalAccessDeniedException}: message and cause are kept.
 */
class DalAccessDeniedExceptionTest {

    @Test
    void constructor_withMessage_setsIt() {
        String expectedMessage = "Access denied for DAL operation";

        DalAccessDeniedException exception = new DalAccessDeniedException(expectedMessage);

        assertEquals(expectedMessage, exception.getMessage());
        assertNull(exception.getCause());
        assertInstanceOf(AccessDeniedException.class, exception, "Should be an instance of AccessDeniedException");
    }

    @Test
    void constructor_withMessageAndCause_setsBoth() {
        String expectedMessage = "Access denied for DAL operation";
        Throwable expectedCause = new RuntimeException("Original cause");

        DalAccessDeniedException exception = new DalAccessDeniedException(expectedMessage, expectedCause);

        assertEquals(expectedMessage, exception.getMessage());
        assertEquals(expectedCause, exception.getCause());
        assertInstanceOf(AccessDeniedException.class, exception, "Should be an instance of AccessDeniedException");
    }
}
