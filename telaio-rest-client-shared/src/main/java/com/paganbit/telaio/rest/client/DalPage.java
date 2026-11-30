package com.paganbit.telaio.rest.client;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * One page of a DAL read, in the {@code PagedModel} shape of the server.
 *
 * @param content the content, possibly empty
 * @param page    the metadata
 * @param <T>     the entity type
 * @author Marco Pagan
 * @since 1.1.0
 */
public record DalPage<T>(List<T> content, Metadata page) {

    /**
     * The metadata of a page.
     *
     * @param size          the requested page size
     * @param number        the zero-based page index
     * @param totalElements the total number of elements
     * @param totalPages    the total number of pages
     */
    public record Metadata(int size, int number, long totalElements, long totalPages) {
    }

    /**
     * Creates the page, copying the content.
     */
    public DalPage {
        content = List.copyOf(content);
        Objects.requireNonNull(page, "page must not be null");
    }

    /**
     * Returns whether the page has elements.
     *
     * @return {@code true} when the content is not empty
     */
    public boolean hasContent() {
        return !content.isEmpty();
    }

    /**
     * Returns whether this is the last page.
     *
     * @return {@code true} on the last page
     */
    public boolean isLast() {
        return page.number() >= page.totalPages() - 1;
    }

    /**
     * Returns the content as a stream.
     *
     * @return the stream
     */
    public Stream<T> stream() {
        return content.stream();
    }
}
