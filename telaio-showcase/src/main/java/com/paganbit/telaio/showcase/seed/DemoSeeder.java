package com.paganbit.telaio.showcase.seed;

/**
 * Seeds the demo data of one aggregate at startup.
 *
 * <p>Implementations are idempotent: a restart against a persistent store does not duplicate the data.</p>
 */
public interface DemoSeeder {

    /**
     * The order of the seeders whose data other seeders look up. Seeders without an order run after them.
     */
    int REFERENCE_DATA = 0;

    /**
     * Seeds the demo data of the aggregate, unless it is already present.
     */
    void seed();
}
