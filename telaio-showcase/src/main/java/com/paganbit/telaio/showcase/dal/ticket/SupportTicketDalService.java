package com.paganbit.telaio.showcase.dal.ticket;

import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;
import com.paganbit.telaio.jpa.JpaDalRepository;
import com.paganbit.telaio.rest.client.blocking.TelaioClient;
import com.paganbit.telaio.rest.client.blocking.v1.DalClient;
import jakarta.persistence.EntityManager;

import java.util.Map;
import java.util.Objects;

/**
 * DAL of {@link SupportTicket} that publishes an entry to the {@code feed} DAL through the Telaio REST client
 * after each create and update.
 *
 * <p>The client calls this same application on the {@code self} connection. The publication runs in the
 * transaction of the write: a failed call rolls the write back, but a write that fails at commit leaves the
 * published entry in place. A demo only: the call holds a database connection for the whole round trip, and
 * it carries one static credential instead of the identity of the caller.</p>
 *
 * <p>Without {@code @DalSecurity}, every operation is allowed.</p>
 */
@DalService(name = "tickets")
public class SupportTicketDalService extends JpaDal<SupportTicket, Long> {

    private final DalClient<FeedActivity, Long> feed;

    /**
     * Creates the DAL.
     *
     * @param repository    the repository of the tickets
     * @param entityManager the entity manager
     * @param telaioClient  the client of the {@code self} connection
     */
    public SupportTicketDalService(
        JpaDalRepository<SupportTicket, Long> repository,
        EntityManager entityManager,
        TelaioClient telaioClient
    ) {
        this.feed = Objects.requireNonNull(telaioClient, "telaioClient must not be null")
            .dal("feed", FeedActivity.class, Long.class);
        super(repository, entityManager);
    }

    @Override
    protected void finalizeAfterCreate(SupportTicket entity) {
        publishActivity("Ticket opened: " + entity.getSubject());
    }

    @Override
    protected void finalizeAfterUpdate(SupportTicket entity) {
        publishActivity("Ticket " + entity.getId() + " updated");
    }

    private void publishActivity(String message) {
        feed.create(Map.of("source", "tickets", "message", message));
    }
}
