package com.paganbit.telaio.showcase.it;

import com.paganbit.telaio.rest.client.DalPage;
import com.paganbit.telaio.rest.client.DalPageRequest;
import com.paganbit.telaio.rest.client.blocking.TelaioClient;
import com.paganbit.telaio.rest.client.blocking.TelaioRestClient;
import com.paganbit.telaio.rest.client.blocking.v1.DalClient;
import com.paganbit.telaio.rest.client.exception.DalClientServerException;
import com.paganbit.telaio.showcase.TestcontainersConfiguration;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.client.support.BasicAuthenticationInterceptor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for the rollback of {@code SupportTicketDalService}: a failed feed call rolls the ticket
 * write back.
 *
 * <p>The {@code self} connection points at a port where nothing listens.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class TicketFeedRollbackIT {

    private static final int[] PORTS = findTwoFreePorts();
    private static final int SERVER_PORT = PORTS[0];
    private static final int DEAD_FEED_PORT = PORTS[1];
    private static final String USER = "user";

    @DynamicPropertySource
    static void wireBrokenSelfConnection(DynamicPropertyRegistry registry) {
        registry.add("server.port", () -> SERVER_PORT);
        // Unreachable target: the in-app feed call will be refused, failing the write.
        registry.add("telaio.rest-client.connections.self.base-url",
            () -> "http://localhost:" + DEAD_FEED_PORT);
    }

    record Ticket(@Nullable Long id, @Nullable String subject, @Nullable String status) {
    }

    private DalClient<Ticket, Long> tickets;

    @BeforeEach
    void setUpClient() {
        TelaioClient client = TelaioRestClient.create(RestClient.builder()
            .baseUrl("http://localhost:" + SERVER_PORT)
            .requestInterceptor(new BasicAuthenticationInterceptor(USER, USER))
            .build());
        tickets = client.dal("tickets", Ticket.class, Long.class);
    }

    @Test
    void create_withFailingFeedCall_rollsBackTheTicket() {
        String subject = "rollback-" + UUID.randomUUID();

        // The in-app feed publication cannot reach the dead port; the unchecked DalClientException
        // propagates and the server answers 5xx.
        Ticket newTicket = new Ticket(null, subject, "OPEN");
        assertThatThrownBy(() -> tickets.create(newTicket))
            .isInstanceOf(DalClientServerException.class);

        // The transaction rolled back: no ticket with that subject was persisted.
        DalPage<Ticket> page = tickets.read("subject ~ '*" + subject + "*'", DalPageRequest.of(0, 10));
        assertThat(page.content()).isEmpty();
    }

    /**
     * Allocates two distinct free ports.
     */
    private static int[] findTwoFreePorts() {
        // Both sockets stay open together, so the OS cannot return the same port twice
        try (ServerSocket first = new ServerSocket(0);
             ServerSocket second = new ServerSocket(0)) {
            return new int[]{first.getLocalPort(), second.getLocalPort()};
        } catch (IOException e) {
            throw new UncheckedIOException("Could not allocate free ports for the test", e);
        }
    }
}
