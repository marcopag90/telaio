package com.paganbit.telaio.jpa.autoconfigure;

import com.paganbit.telaio.core.autoconfigure.TelaioCoreAutoConfiguration;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import com.paganbit.telaio.jpa.filter.JsonAwareFilterSpecificationConverter;
import com.turkraft.springfilter.converter.FilterSpecificationConverter;
import com.turkraft.springfilter.converter.FilterSpecificationConverterImpl;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;

/**
 * {@link EnableAutoConfiguration Autoconfiguration} of telaio-jpa.
 *
 * <p>Active with a {@link DataSource} and Spring Filter on the classpath. Registers the
 * {@link JsonAwareFilterSpecificationConverter} as the primary {@link FilterSpecificationConverter},
 * decorating the one of Spring Filter.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@AutoConfiguration(after = {TelaioCoreAutoConfiguration.class, FilterSpecificationConverterImpl.class})
@ConditionalOnClass({DataSource.class, FilterSpecificationConverter.class})
public class TelaioJpaAutoConfiguration {

    /**
     * The primary converter, registered when the converter of Spring Filter is present and no other
     * converter bean is declared.
     *
     * @param delegate     the converter of Spring Filter
     * @param pathResolver the resolver of the JSON names of the properties
     * @return the converter
     */
    @Bean
    @Primary
    @ConditionalOnBean(FilterSpecificationConverterImpl.class)
    @ConditionalOnMissingBean(
        value = FilterSpecificationConverter.class,
        ignored = FilterSpecificationConverterImpl.class
    )
    FilterSpecificationConverter jsonAwareFilterSpecificationConverter(
        FilterSpecificationConverterImpl delegate,
        JsonPropertyPathResolver pathResolver
    ) {
        return new JsonAwareFilterSpecificationConverter(delegate, pathResolver);
    }
}
