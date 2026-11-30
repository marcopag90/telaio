package com.paganbit.telaio.showcase.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.datatype.hibernate7.Hibernate7Module;

/**
 * Jackson configuration of the showcase: the JPA {@code @Transient} fields, such as {@code Product.profit},
 * are serialized.
 */
@Configuration
public class JacksonConfiguration {

    // Re-registers the Hibernate module, which honors @Transient by default, with that feature off
    @Bean
    JsonMapperBuilderCustomizer hibernateTransientSerializationCustomizer() {
        return builder -> builder.addModule(
            new Hibernate7Module().disable(Hibernate7Module.Feature.USE_TRANSIENT_ANNOTATION));
    }
}
