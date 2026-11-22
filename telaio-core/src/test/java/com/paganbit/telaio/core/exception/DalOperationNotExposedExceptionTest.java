package com.paganbit.telaio.core.exception;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.channel.DalChannel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DalOperationNotExposedException}: DAL, operation, and channel are carried and named in the
 * message.
 */
class DalOperationNotExposedExceptionTest {

    @Test
    void constructor_carriesDalOperationAndChannel() {
        DalChannel channel = DalChannel.of("rest");

        DalOperationNotExposedException exception =
            new DalOperationNotExposedException("articles", DalOperationType.DELETE, channel);

        assertThat(exception.dalName()).isEqualTo("articles");
        assertThat(exception.operation()).isEqualTo(DalOperationType.DELETE);
        assertThat(exception.channel()).isEqualTo(channel);
        assertThat(exception).hasMessage("Operation DELETE of DAL 'articles' is not exposed on channel 'rest'");
    }
}
