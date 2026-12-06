package com.paganbit.telaio.core.beans;

import java.util.Map;

/**
 * Merges a map of properties into an existing entity.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalPropertyMerger {

    /**
     * Merges the given property values into the target, in place.
     *
     * @param properties the properties to apply, keyed by property name
     * @param target     the entity that receives them
     */
    void merge(Map<String, Object> properties, Object target);
}
