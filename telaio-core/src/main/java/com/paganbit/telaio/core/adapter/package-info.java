/**
 * The operation adapter chain: how a channel reaches a DAL.
 *
 * <p>Core builds one chain per (channel, DAL). A channel module never calls a
 * {@link com.paganbit.telaio.core.Dal} bean directly: it resolves the chain from the registry and
 * invokes it, so that every cross-cutting concern woven around the adapter applies on every call. The
 * package holds two families of types, told apart by their names:</p>
 * <ul>
 *   <li><strong>The operation model</strong>, named {@code DalOperation*}: the
 *   {@link com.paganbit.telaio.core.adapter.DalOperationAdapter} contract a channel invokes, the
 *   {@link com.paganbit.telaio.core.adapter.DalOperationType} enum, and the
 *   {@link com.paganbit.telaio.core.adapter.DalOperation} marker that ties a method to its type.</li>
 *   <li><strong>The chain</strong>, named after what each piece does.
 *   {@link com.paganbit.telaio.core.adapter.DelegatingDalOperationAdapter} is the innermost link, over
 *   the {@code Dal}. {@link com.paganbit.telaio.core.adapter.DalExposureInterceptor} is core's own
 *   outermost link. {@link com.paganbit.telaio.core.adapter.DalAdapterInterceptorProvider} is the SPI
 *   through which other modules add their links, such as audit and security; each provider receives a
 *   {@link com.paganbit.telaio.core.adapter.DalAdapterContext}.</li>
 * </ul>
 *
 * <p>{@link com.paganbit.telaio.core.adapter.DalOperationAdapterAssembler} builds the chains once every
 * singleton exists and publishes them to the
 * {@link com.paganbit.telaio.core.adapter.DalOperationAdapterRegistry}, keyed by channel and DAL name.
 * Interceptors here are named after the concern they apply, never after what they intercept.</p>
 *
 * <p>Exposure is enforced per operation and per channel. The channel's
 * {@link com.paganbit.telaio.core.channel.DalChannelDefinition} says which operations a DAL exposes.
 * The assembler builds no chain when the answer is empty, and the exposure interceptor rejects the
 * operations outside the answer. An internal DAL gets no chain on any channel.</p>
 *
 * @since 1.0.0
 */
@NullMarked
package com.paganbit.telaio.core.adapter;

import org.jspecify.annotations.NullMarked;
