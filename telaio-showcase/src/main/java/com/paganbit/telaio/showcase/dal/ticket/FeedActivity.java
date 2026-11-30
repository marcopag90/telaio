package com.paganbit.telaio.showcase.dal.ticket;

import org.jspecify.annotations.Nullable;

/**
 * Client-side view of a {@code feed} entry, the type of the {@code DalClient} of
 * {@link SupportTicketDalService}.
 *
 * @param id      the identifier of the entry
 * @param source  the source of the activity
 * @param message the message of the activity
 */
public record FeedActivity(@Nullable Long id, @Nullable String source, @Nullable String message) {
}
