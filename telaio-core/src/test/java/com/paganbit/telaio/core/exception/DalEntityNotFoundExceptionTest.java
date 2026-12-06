package com.paganbit.telaio.core.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link DalEntityNotFoundException}: the message names the entity and the identifier.
 */
class DalEntityNotFoundExceptionTest {

    private static class DummyEntity {
    }

    @Test
    void constructor_buildsTheMessageFromEntityNameAndId() {
        Long id = 42L;

        final var ex = new DalEntityNotFoundException(DummyEntity.class, id);

        assertEquals("DummyEntity was not found for id: [42]", ex.getMessage());
    }
}
