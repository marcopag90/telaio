package com.paganbit.telaio.metrics.store;

import com.paganbit.telaio.metrics.model.DalMetricsBucket;

import java.util.List;

/**
 * Persists completed buckets.
 *
 * <p>Every bean of this type receives each flush. A failure is logged and never affects the other stores.
 * The same bucket key may be stored more than once; implementations add such buckets together.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalMetricsStore {

    /**
     * Persists buckets.
     *
     * @param buckets the buckets to persist, never empty
     */
    void store(List<DalMetricsBucket> buckets);
}
