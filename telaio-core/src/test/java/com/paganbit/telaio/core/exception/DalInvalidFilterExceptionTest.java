package com.paganbit.telaio.core.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DalInvalidFilterException}: constructors keep message and cause, and the factory names
 * segment and path.
 */
class DalInvalidFilterExceptionTest {

    @Test
    void constructor_withMessage_setsIt() {
        DalInvalidFilterException exception = new DalInvalidFilterException("unsupported function");

        assertEquals("unsupported function", exception.getMessage());
        assertNull(exception.getCause());
        assertInstanceOf(RuntimeException.class, exception);
    }

    @Test
    void constructor_withMessageAndCause_setsBoth() {
        IllegalArgumentException cause = new IllegalArgumentException("boom");

        DalInvalidFilterException exception = new DalInvalidFilterException("cannot apply filter", cause);

        assertEquals("cannot apply filter", exception.getMessage());
        assertSame(cause, exception.getCause());
    }

    @Test
    void unknownField_namesTheSegmentAndTheWholePath() {
        DalInvalidFilterException exception = DalInvalidFilterException.unknownField("depth", "dims.depth");

        assertEquals("Unknown filter field 'depth' in 'dims.depth'", exception.getMessage());
        assertNull(exception.getCause());
    }
}
