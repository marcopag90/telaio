package com.paganbit.telaio.core.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DalNotFoundException}: the message names the DAL, and the exception is a registry failure.
 */
class DalNotFoundExceptionTest {

    @Test
    void constructor_buildsTheMessageFromTheName() {
        String dalName = "testDal";
        String expectedMessage = "DAL service not found: testDal";

        DalNotFoundException exception = new DalNotFoundException(dalName);

        assertEquals(expectedMessage, exception.getMessage());
        assertNull(exception.getCause());
        assertInstanceOf(DalRegistryException.class, exception);
    }
}
