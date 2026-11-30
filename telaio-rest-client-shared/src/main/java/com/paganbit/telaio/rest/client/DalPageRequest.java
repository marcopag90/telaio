package com.paganbit.telaio.rest.client;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The paging and sorting of a DAL read: the {@code page}, {@code size}, and {@code sort} query parameters.
 *
 * <p>A {@code null} page or size is not sent, and the server applies its default.</p>
 *
 * @param page the zero-based page index, or {@code null} for the server default
 * @param size the page size, or {@code null} for the server default
 * @param sort the sort orders, in sequence, possibly empty
 * @author Marco Pagan
 * @since 1.1.0
 */
public record DalPageRequest(@Nullable Integer page, @Nullable Integer size, List<DalSort> sort) {

    /**
     * Creates the request, copying the sort orders.
     *
     * @throws IllegalArgumentException when the page is negative or the size is below 1
     */
    public DalPageRequest {
        if (page != null && page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size != null && size < 1) {
            throw new IllegalArgumentException("size must be at least 1");
        }
        sort = List.copyOf(sort);
    }

    /**
     * Returns a request without paging or sorting.
     *
     * @return the request
     */
    public static DalPageRequest unpaged() {
        return new DalPageRequest(null, null, List.of());
    }

    /**
     * Returns a request with a page index and size, without sorting.
     *
     * @param page the zero-based page index
     * @param size the page size
     * @return the request
     */
    public static DalPageRequest of(int page, int size) {
        return new DalPageRequest(page, size, List.of());
    }

    /**
     * Returns a copy of this request with the given sort orders.
     *
     * @param sort the sort orders
     * @return the copy
     */
    public DalPageRequest withSort(DalSort... sort) {
        return new DalPageRequest(page, size, List.of(sort));
    }
}
