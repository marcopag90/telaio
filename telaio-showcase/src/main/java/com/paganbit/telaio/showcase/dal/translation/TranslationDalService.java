package com.paganbit.telaio.showcase.dal.translation;

import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;
import com.paganbit.telaio.metrics.annotation.DalMetrics;

/**
 * DAL of {@link Translation}, keyed by a composite identifier.
 *
 * <p>The identifier travels as a JSON object in the bodies, and as URL-safe Base64 of its JSON form in the
 * path.</p>
 *
 * <p>Without {@code @DalSecurity}, every operation is allowed. Metrics are disabled.</p>
 */
@DalService(name = "translations")
@DalMetrics(enabled = false)
public class TranslationDalService extends JpaDal<Translation, TranslationId> {
}
