package com.paganbit.telaio.showcase.dal.bulletin;

import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;
import com.paganbit.telaio.metrics.annotation.DalMetrics;
import com.paganbit.telaio.security.annotation.DalSecurity;

/**
 * DAL of {@link Bulletin} with per-principal authorization.
 *
 * <p>{@link AdminWritesDalAuthAdapter} denies the writes of every principal but {@code ADMIN} with a
 * {@code 403}.</p>
 *
 * <p>Metrics are disabled.</p>
 */
@DalService(name = "bulletins")
@DalSecurity(authAdapterClass = AdminWritesDalAuthAdapter.class)
@DalMetrics(enabled = false)
public class BulletinDalService extends JpaDal<Bulletin, Long> {
}
