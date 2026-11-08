package com.paganbit.telaio.core.adapter;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.exception.DalEntityNotFoundException;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;
import java.util.Optional;

/**
 * Base {@link DalOperationAdapter} backed by a {@link Dal}, exposing the entity directly to the caller.
 *
 * <p>Every operation delegates to the corresponding {@code Dal} method and returns its result as is:
 * the entity, untouched. A {@link #readOne(Object)} that finds nothing raises a
 * {@link DalEntityNotFoundException}, the same failure the {@code Dal} raises on update and delete, so
 * a missing or hidden entity is reported identically on every operation.</p>
 *
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 3.0.0
 */
public class DelegatingDalOperationAdapter<I> implements DalOperationAdapter<I> {

    private final Dal<?, I> delegate;

    /**
     * Creates the adapter over the given DAL.
     *
     * @param delegate the DAL every operation delegates to
     */
    public DelegatingDalOperationAdapter(Dal<?, I> delegate) {
        this.delegate = delegate;
    }

    @Override
    public Object create(Map<String, Object> input) {
        return delegate.create(input);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Page<Object> read(@Nullable FilterNode filter, Pageable pageable) {
        return (Page<Object>) delegate.read(filter, pageable);
    }

    @Override
    public Object readOne(I id) {
        return delegate.readOne(id).orElseThrow(() -> new DalEntityNotFoundException(delegate.getEntityClass(), id));
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<Object> update(I id, Map<String, Object> patch) {
        return (Optional<Object>) delegate.update(id, patch);
    }

    @Override
    public void delete(I id) {
        delegate.delete(id);
    }
}
