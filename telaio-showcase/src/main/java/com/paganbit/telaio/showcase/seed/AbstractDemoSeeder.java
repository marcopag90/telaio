package com.paganbit.telaio.showcase.seed;

import org.springframework.data.repository.CrudRepository;

import java.util.Objects;

/**
 * {@link DemoSeeder} that populates its aggregate only when the repository of the aggregate is empty.
 */
public abstract class AbstractDemoSeeder implements DemoSeeder {

    private final CrudRepository<?, ?> repository;

    /**
     * Creates the seeder.
     *
     * @param repository the repository of the aggregate
     */
    protected AbstractDemoSeeder(CrudRepository<?, ?> repository) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
    }

    @Override
    public final void seed() {
        if (repository.count() > 0) {
            return;
        }
        populate();
    }

    /**
     * Writes the demo data of the aggregate. Invoked only when the repository is empty.
     */
    protected abstract void populate();
}
