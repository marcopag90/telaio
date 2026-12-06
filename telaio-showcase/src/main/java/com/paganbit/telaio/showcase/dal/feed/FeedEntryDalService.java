package com.paganbit.telaio.showcase.dal.feed;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;
import com.paganbit.telaio.metrics.annotation.DalMetrics;
import com.paganbit.telaio.web.annotation.DalWeb;

/**
 * DAL of {@link FeedEntry}, append-only on REST.
 *
 * <p>{@code @DalWeb} exposes only create and read on REST, so the item URI answers {@code 404}. In-process
 * callers keep every operation.</p>
 *
 * <p>Without {@code @DalSecurity}, every operation is allowed. Metrics are disabled.</p>
 */
@DalService(name = "feed")
@DalWeb(operations = {DalOperationType.CREATE, DalOperationType.READ})
@DalMetrics(enabled = false)
public class FeedEntryDalService extends JpaDal<FeedEntry, Long> {
}
