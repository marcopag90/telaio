package com.paganbit.telaio.web;

import org.springdoc.core.customizers.OpenApiCustomizer;

/**
 * An {@link OpenApiCustomizer} applied to the default OpenAPI document and to the {@code TELAIO}
 * {@link org.springdoc.core.models.GroupedOpenApi} group, never to another group.
 *
 * <p>Every bean of this type is registered as a customizer of that group.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface TelaioOpenApiGroupCustomizer extends OpenApiCustomizer {
}
