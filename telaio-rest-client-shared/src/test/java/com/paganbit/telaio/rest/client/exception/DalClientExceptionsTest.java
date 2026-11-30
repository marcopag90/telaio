package com.paganbit.telaio.rest.client.exception;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@link DalClientException} subclasses without a response: message and cause.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DalClientExceptionsTest {

    @Test
    void transportException_carriesMessageAndCause() {
        Throwable cause = new ConnectException("connection refused");

        DalClientTransportException ex = new DalClientTransportException("I/O failure", cause);

        assertThat(ex.getMessage()).isEqualTo("I/O failure");
        assertThat(ex.getCause()).isSameAs(cause);
        assertThat(ex).isInstanceOf(DalClientException.class);
    }

    @Test
    void encodingException_carriesMessageAndCause() {
        Throwable cause = new IllegalArgumentException("bad id");

        DalClientEncodingException ex = new DalClientEncodingException("cannot encode id", cause);

        assertThat(ex.getMessage()).isEqualTo("cannot encode id");
        assertThat(ex.getCause()).isSameAs(cause);
        assertThat(ex).isInstanceOf(DalClientException.class);
    }

    @Test
    void malformedResponseException_withMessageOnly_hasNoCause() {
        DalClientMalformedResponseException ex =
            new DalClientMalformedResponseException("not a page");

        assertThat(ex.getMessage()).isEqualTo("not a page");
        assertThat(ex.getCause()).isNull();
    }

    @Test
    void malformedResponseException_carriesMessageAndCause() {
        Throwable cause = new RuntimeException("parse error");

        DalClientMalformedResponseException ex =
            new DalClientMalformedResponseException("not a page", cause);

        assertThat(ex.getMessage()).isEqualTo("not a page");
        assertThat(ex.getCause()).isSameAs(cause);
    }
}
