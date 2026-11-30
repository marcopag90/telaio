package com.paganbit.telaio.web.channel;

import com.paganbit.telaio.core.channel.DalChannel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DalChannels}: the id of the REST channel.
 */
class DalChannelsTest {

    @Test
    void rest_isTheRestChannelId() {
        assertThat(DalChannel.of("rest"))
            .isEqualTo(DalChannels.REST)
            .isNotEqualTo(DalChannel.IN_PROCESS);
    }
}
