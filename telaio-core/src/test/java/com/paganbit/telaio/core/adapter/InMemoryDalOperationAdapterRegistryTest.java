package com.paganbit.telaio.core.adapter;

import com.paganbit.telaio.core.channel.DalChannel;
import com.paganbit.telaio.core.exception.DalNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link InMemoryDalOperationAdapterRegistry}: adapters are keyed by (channel, name),
 * the first registration wins, equal channel instances share a key, and a miss throws
 * {@link DalNotFoundException}.
 */
class InMemoryDalOperationAdapterRegistryTest {

    private static final DalChannel REST = DalChannel.of("rest");
    private static final DalChannel AGENT = DalChannel.of("agent");

    private InMemoryDalOperationAdapterRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new InMemoryDalOperationAdapterRegistry();
    }

    @Test
    void get_afterRegister_returnsTheStoredAdapter() {
        DalOperationAdapter<?> adapter = mock(DalOperationAdapter.class);

        registry.register(REST, "myDal", adapter);

        assertSame(adapter, registry.get(REST, "myDal"));
    }

    @Test
    void get_withUnknownName_throwsDalNotFoundException() {
        DalNotFoundException ex = assertThrows(
            DalNotFoundException.class,
            () -> registry.get(REST, "unknown")
        );
        assertTrue(ex.getMessage().contains("unknown"));
    }

    @Test
    void get_onAChannelTheDalIsNotRegisteredOn_throwsDalNotFoundException() {
        DalOperationAdapter<?> adapter = mock(DalOperationAdapter.class);
        registry.register(REST, "myDal", adapter);

        assertThrows(DalNotFoundException.class, () -> registry.get(AGENT, "myDal"));
    }

    @Test
    void register_withTheSameNameOnTwoChannels_holdsTwoIndependentAdapters() {
        DalOperationAdapter<?> restAdapter = mock(DalOperationAdapter.class);
        DalOperationAdapter<?> agentAdapter = mock(DalOperationAdapter.class);

        registry.register(REST, "myDal", restAdapter);
        registry.register(AGENT, "myDal", agentAdapter);

        assertSame(restAdapter, registry.get(REST, "myDal"));
        assertSame(agentAdapter, registry.get(AGENT, "myDal"));
    }

    @Test
    void register_whenCalledTwice_firstRegistrationWins() {
        DalOperationAdapter<?> first = mock(DalOperationAdapter.class);
        DalOperationAdapter<?> second = mock(DalOperationAdapter.class);

        registry.register(REST, "myDal", first);
        registry.register(REST, "myDal", second);

        assertSame(first, registry.get(REST, "myDal"), "First registration should win");
    }

    @Test
    void get_withAnotherChannelInstanceOfTheSameId_returnsTheSameAdapter() {
        DalOperationAdapter<?> adapter = mock(DalOperationAdapter.class);

        registry.register(DalChannel.of("rest"), "myDal", adapter);

        assertSame(adapter, registry.get(REST, "myDal"));
    }
}
