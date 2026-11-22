/**
 * The operation adapter chain: how a channel reaches a DAL.
 *
 * <p>Core builds one chain per (channel, DAL). The package holds two families of types:</p>
 * <ul>
 *   <li><strong>The operation model</strong>, named {@code DalOperation*}: the
 *   {@link com.paganbit.telaio.core.adapter.DalOperationAdapter} contract a channel invokes, the
 *   {@link com.paganbit.telaio.core.adapter.DalOperationType} enum, and the
 *   {@link com.paganbit.telaio.core.adapter.DalOperation} marker that ties a method to its type.</li>
 *   <li><strong>The chain</strong>, named after what each piece does:
 *   {@link com.paganbit.telaio.core.adapter.DelegatingDalOperationAdapter} over the {@code Dal},
 *   {@link com.paganbit.telaio.core.adapter.DalExposureInterceptor} outermost, and the interceptors
 *   other modules supply through {@link com.paganbit.telaio.core.adapter.DalAdapterInterceptorProvider},
 *   each given a {@link com.paganbit.telaio.core.adapter.DalAdapterContext}.</li>
 * </ul>
 *
 * <p>{@link com.paganbit.telaio.core.adapter.DalOperationAdapterAssembler} builds the chains and
 * publishes them to the {@link com.paganbit.telaio.core.adapter.DalOperationAdapterRegistry}, keyed by
 * channel and DAL name. Exposure is enforced per operation and per channel; an internal DAL, or one
 * exposing no operation on a channel, has no chain there.</p>
 *
 * @since 1.0.0
 */
@NullMarked
package com.paganbit.telaio.core.adapter;

import org.jspecify.annotations.NullMarked;
