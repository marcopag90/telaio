package com.paganbit.telaio.rest.client;

import java.util.Objects;

/**
 * One sort order of a {@link DalPageRequest}: a {@code sort=property,direction} query parameter.
 *
 * <p>The property is the JSON name of the field.</p>
 *
 * @param property  the JSON name of the field
 * @param direction the direction
 * @author Marco Pagan
 * @since 1.1.0
 */
public record DalSort(String property, Direction direction) {

    /**
     * The sort direction.
     */
    public enum Direction {
        /**
         * Ascending.
         */
        ASC,
        /**
         * Descending.
         */
        DESC
    }

    /**
     * Creates the sort order.
     */
    public DalSort {
        Objects.requireNonNull(property, "property must not be null");
        Objects.requireNonNull(direction, "direction must not be null");
    }

    /**
     * Returns an ascending order on a field.
     *
     * @param property the JSON name of the field
     * @return the order
     */
    public static DalSort asc(String property) {
        return new DalSort(property, Direction.ASC);
    }

    /**
     * Returns a descending order on a field.
     *
     * @param property the JSON name of the field
     * @return the order
     */
    public static DalSort desc(String property) {
        return new DalSort(property, Direction.DESC);
    }
}
