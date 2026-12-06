package com.paganbit.telaio.rest.client.internal;

import com.turkraft.springfilter.converter.FilterStringConverter;
import com.turkraft.springfilter.converter.FilterStringConverterImpl;
import org.springframework.core.convert.support.DefaultConversionService;

/**
 * Factory of the fallback {@link FilterStringConverter} of the client, over the shared default conversion
 * service of Spring.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public final class DalFilterStringConverters {

    private DalFilterStringConverters() {
    }

    /**
     * Returns a new fallback converter, which renders filter trees to strings only.
     *
     * @return the converter
     */
    public static FilterStringConverter pinned() {
        return new FilterStringConverterImpl(
            (input, context) -> {
                throw new UnsupportedOperationException(
                    "The Telaio client renders filters node-to-string only");
            },
            DefaultConversionService.getSharedInstance()
        );
    }
}
