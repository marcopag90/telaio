package com.paganbit.telaio.showcase;

import com.paganbit.telaio.showcase.seed.DemoSeeder;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Runs every {@link DemoSeeder} at startup, in {@link org.springframework.core.annotation.Order} order.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final List<DemoSeeder> seeders;

    /**
     * Creates the initializer.
     *
     * @param seeders the seeders to run
     */
    public DataInitializer(List<DemoSeeder> seeders) {
        this.seeders = List.copyOf(seeders);
    }

    @Override
    public void run(String... args) {
        seeders.forEach(DemoSeeder::seed);
    }
}
