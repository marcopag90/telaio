package com.paganbit.telaio.core.channel;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DalChannel}: a channel is its id, case-sensitively; a blank id is rejected;
 * and {@code IN_PROCESS} is the channel with the {@code in-process} id.
 */
class DalChannelTest {

    @Test
    void of_keepsTheId() {
        DalChannel channel = DalChannel.of("rest");

        assertThat(channel.id()).isEqualTo("rest");
        assertThat(channel).hasToString("rest");
    }

    @Test
    void of_withBlankId_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> DalChannel.of("  "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("blank");
    }

    @Test
    void equals_withTheSameId_isTrueAndHashCodesMatch() {
        DalChannel first = DalChannel.of("agent");
        DalChannel second = DalChannel.of("agent");

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }

    @Test
    void equals_withDifferentOrDifferentlyCasedIds_isFalse() {
        assertThat(DalChannel.of("rest")).isNotEqualTo(DalChannel.of("Rest"));
        assertThat(DalChannel.of("rest")).isNotEqualTo(DalChannel.IN_PROCESS);
    }

    @Test
    void inProcess_isTheChannelWithTheInProcessId() {
        assertThat(DalChannel.IN_PROCESS.id()).isEqualTo("in-process");
        assertThat(DalChannel.of("in-process")).isEqualTo(DalChannel.IN_PROCESS);
    }
}
