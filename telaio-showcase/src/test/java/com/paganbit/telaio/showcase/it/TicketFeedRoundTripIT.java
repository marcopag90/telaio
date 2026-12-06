package com.paganbit.telaio.showcase.it;

import com.paganbit.telaio.rest.client.DalPage;
import com.paganbit.telaio.rest.client.DalPageRequest;
import com.paganbit.telaio.rest.client.blocking.TelaioClient;
import com.paganbit.telaio.rest.client.blocking.TelaioRestClient;
import com.paganbit.telaio.rest.client.blocking.v1.DalClient;
import com.paganbit.telaio.showcase.TestcontainersConfiguration;
import com.paganbit.telaio.showcase.dal.ticket.FeedActivity;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Integration tests for the round trip of {@code SupportTicketDalService}: a ticket create or update
 * publishes an activity to the {@code feed} DAL.
 *
 * <p>The application runs on a fixed port, known before the context starts, since the client binds its base
 * URL at startup.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class TicketFeedRoundTripIT {

    private static final int PORT = findFreePort();
    private static final String USER = "user";

    @DynamicPropertySource
    static void wireSelfConnection(DynamicPropertyRegistry registry) {
        registry.add("server.port", () -> PORT);
        registry.add("telaio.rest-client.connections.self.base-url", () -> "http://localhost:" + PORT);
    }

    record Ticket(@Nullable Long id, @Nullable String subject, @Nullable String status) {
    }

    private DalClient<Ticket, Long> tickets;
    private DalClient<FeedActivity, Long> feed;

    @BeforeEach
    void setUpClient() {
        TelaioClient client = TelaioRestClient.create(RestClient.builder()
            .baseUrl("http://localhost:" + PORT)
            .requestInterceptor(new BasicAuthenticationInterceptor(USER, USER))
            .build());
        tickets = client.dal("tickets", Ticket.class, Long.class);
        feed = client.dal("feed", FeedActivity.class, Long.class);
    }

    @Test
    void create_publishesAnOpenedActivity() {
        String subject = "vpn-access-" + UUID.randomUUID();

        Ticket created = tickets.create(new Ticket(null, subject, "OPEN"));
        assertThat(created.id()).isNotNull();

        DalPage<FeedActivity> activities = feed.read(
            "message ~ '*" + subject + "*'", DalPageRequest.of(0, 10));
        assertThat(activities.content())
            .singleElement()
            .satisfies(activity -> {
                assertThat(activity.source()).isEqualTo("tickets");
                assertThat(activity.message()).isEqualTo("Ticket opened: " + subject);
            });
    }

    @Test
    void update_publishesAnUpdatedActivity() {
        String subject = "laptop-swap-" + UUID.randomUUID();
        Ticket created = tickets.create(new Ticket(null, subject, "OPEN"));
        assertNotNull(created.id());
        long id = created.id();

        Optional<Ticket> updated = tickets.update(id, Map.of("status", "CLOSED"));
        assertThat(updated).hasValueSatisfying(t -> assertThat(t.status()).isEqualTo("CLOSED"));

        DalPage<FeedActivity> activities = feed.read(
            "message : 'Ticket " + id + " updated'", DalPageRequest.of(0, 10));
        assertThat(activities.content())
            .singleElement()
            .satisfies(activity -> assertThat(activity.source()).isEqualTo("tickets"));
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not allocate a free port for the test server", e);
        }
    }
}
