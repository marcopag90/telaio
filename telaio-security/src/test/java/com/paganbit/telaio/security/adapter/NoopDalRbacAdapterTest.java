package com.paganbit.telaio.security.adapter;

import com.paganbit.telaio.core.adapter.DalOperationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link NoopDalRbacAdapter}: payloads and results pass through unchanged, and any property can
 * be filtered on.
 */
@ExtendWith(MockitoExtension.class)
class NoopDalRbacAdapterTest {

    @Mock
    private Authentication mockAuthentication;

    private NoopDalRbacAdapter<TestDto> adapter;
    private Map<String, Object> testInput;
    private TestDto testDto;

    @BeforeEach
    void setUp() {
        adapter = new NoopDalRbacAdapter<>();
        testInput = new HashMap<>();
        testInput.put("key1", "value1");
        testInput.put("key2", 123);
        testDto = new TestDto("test");
    }

    @Test
    void filterInput_forCreate_returnsTheInputUnchanged() {
        Map<String, Object> result = adapter.filterInput(DalOperationType.CREATE, testInput, mockAuthentication);
        assertSame(testInput, result);
        assertEquals(testInput, result);
    }

    @Test
    void filterInput_forUpdate_returnsTheInputUnchanged() {
        Map<String, Object> result = adapter.filterInput(DalOperationType.UPDATE, testInput, mockAuthentication);
        assertSame(testInput, result);
        assertEquals(testInput, result);
    }

    @Test
    void filterOutput_forCreate_returnsTheEntityUnchanged() {
        assertSame(testDto, adapter.filterOutput(DalOperationType.CREATE, testDto, mockAuthentication));
    }

    @Test
    void filterOutput_forRead_returnsTheEntityUnchanged() {
        assertSame(testDto, adapter.filterOutput(DalOperationType.READ, testDto, mockAuthentication));
    }

    @Test
    void filterOutput_forReadOne_returnsTheEntityUnchanged() {
        assertSame(testDto, adapter.filterOutput(DalOperationType.READ_ONE, testDto, mockAuthentication));
    }

    @Test
    void filterOutput_forUpdate_returnsTheEntityUnchanged() {
        assertSame(testDto, adapter.filterOutput(DalOperationType.UPDATE, testDto, mockAuthentication));
    }

    @Test
    void canFilterOn_isTrueForAnyProperty() {
        assertTrue(adapter.canFilterOn("name", mockAuthentication));
        assertTrue(adapter.canFilterOn("nested.secret", mockAuthentication));
    }

    record TestDto(String name) {
    }
}
