/**
 * The channel model: who may call a DAL, and which operations it may call.
 *
 * <p>A {@link com.paganbit.telaio.core.channel.DalChannel} identifies an invocation channel. Core knows
 * only {@link com.paganbit.telaio.core.channel.DalChannel#IN_PROCESS}; every other channel is declared
 * by the module that owns it, through the single
 * {@link com.paganbit.telaio.core.channel.DalChannelDefinition} bean it registers, which also states
 * the operations each DAL exposes on that channel. Core enforces that answer; see
 * {@link com.paganbit.telaio.core.adapter}.</p>
 *
 * @since 3.0.0
 */
@NullMarked
package com.paganbit.telaio.core.channel;

import org.jspecify.annotations.NullMarked;
