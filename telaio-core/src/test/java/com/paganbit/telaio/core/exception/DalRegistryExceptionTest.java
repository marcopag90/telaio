package com.paganbit.telaio.core.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests for {@link DalRegistryException}: constructors keep message and cause.
 */
class DalRegistryExceptionTest {

    @Test
    void constructor_withMessage_setsIt() {
        String expectedMessage = "Registry error";

        DalRegistryException exception = new DalRegistryException(expectedMessage);

        assertEquals(expectedMessage, exception.getMessage());
        assertNull(exception.getCause());
    }

    @Test
    void constructor_withMessageAndCause_setsBoth() {
        String expectedMessage = "Registry error";
        Throwable expectedCause = new RuntimeException("Original cause");

        DalRegistryException exception = new DalRegistryException(expectedMessage, expectedCause);

        assertEquals(expectedMessage, exception.getMessage());
        assertEquals(expectedCause, exception.getCause());
    }
}
