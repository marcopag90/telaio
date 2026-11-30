package com.paganbit.telaio.showcase.dal.announcement;

import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;
import com.paganbit.telaio.metrics.annotation.DalMetrics;

/**
 * DAL of {@link Announcement} with no cross-cutting concern.
 *
 * <p>Without {@code @DalSecurity}, every operation is allowed. Metrics are disabled.</p>
 */
@DalService(name = "announcements")
@DalMetrics(enabled = false)
public class AnnouncementDalService extends JpaDal<Announcement, Long> {
}
