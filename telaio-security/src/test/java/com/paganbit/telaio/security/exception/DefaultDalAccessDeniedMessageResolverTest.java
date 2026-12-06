package com.paganbit.telaio.security.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link DefaultDalAccessDeniedMessageResolver}: each message names the DAL and, for by-id
 * operations, the identifier.
 */
class DefaultDalAccessDeniedMessageResolverTest {

    private DefaultDalAccessDeniedMessageResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new DefaultDalAccessDeniedMessageResolver();
    }

    @Test
    void forCreate_namesTheDal() {
        assertEquals("Not authorized to create entity in DAL [testDal]", resolver.forCreate("testDal"));
    }

    @Test
    void forRead_namesTheDal() {
        assertEquals("Not authorized to read entities in DAL [testDal]", resolver.forRead("testDal"));
    }

    @Test
    void forReadOne_namesTheDalAndTheId() {
        assertEquals(
            "Not authorized to read entity with ID [123] in DAL [testDal]",
            resolver.forReadOne("testDal", 123L));
    }

    @Test
    void forUpdate_namesTheDalAndTheId() {
        assertEquals(
            "Not authorized to update entity with ID [123] in DAL [testDal]",
            resolver.forUpdate("testDal", 123L));
    }

    @Test
    void forDelete_namesTheDalAndTheId() {
        assertEquals(
            "Not authorized to delete entity with ID [123] in DAL [testDal]",
            resolver.forDelete("testDal", 123L));
    }
}
