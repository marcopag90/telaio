package com.paganbit.telaio.core.beans;

import org.springframework.util.CollectionUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Default {@link DalPropertyMerger} implementation based on Jackson.
 *
 * <p>Applies a (possibly partial and nested) property map onto an existing entity instance following
 * <a href="https://www.rfc-editor.org/rfc/rfc7396">JSON Merge Patch (RFC 7396)</a> semantics:</p>
 * <ul>
 *   <li>present scalar properties are set/replaced;</li>
 *   <li>nested objects are <strong>merged recursively</strong> onto the existing nested instance;</li>
 *   <li>collections, arrays, and maps are <strong>replaced wholesale</strong> (not merged element-wise);</li>
 *   <li>a {@code null} value clears the property;</li>
 *   <li>absent keys are left untouched.</li>
 * </ul>
 *
 * <p>Property names, formats, and strictness on unknown properties follow the given
 * {@link ObjectMapper}.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DefaultDalPropertyMerger implements DalPropertyMerger {

    private final ObjectMapper mergeMapper;

    /**
     * Creates the merger.
     *
     * @param objectMapper the mapper whose configuration the merge follows
     */
    public DefaultDalPropertyMerger(ObjectMapper objectMapper) {
        // Deep-merge POJOs (RFC 7396), but replace containers wholesale. Jackson resolves the per-type
        // merge override by the property's declared raw type and does not cascade from Collection to its
        // subtypes, so the common container interfaces are registered explicitly.
        this.mergeMapper = objectMapper.rebuild()
            .defaultMergeable(true)
            .withConfigOverride(Collection.class, override -> override.setMergeable(false))
            .withConfigOverride(List.class, override -> override.setMergeable(false))
            .withConfigOverride(Set.class, override -> override.setMergeable(false))
            .withConfigOverride(Map.class, override -> override.setMergeable(false))
            .build();
    }

    /**
     * {@inheritDoc}
     *
     * <p>Does nothing when {@code properties} is empty.</p>
     */
    @Override
    public void merge(Map<String, Object> properties, Object target) {
        if (CollectionUtils.isEmpty(properties)) {
            return;
        }
        mergeMapper.updateValue(target, properties);
    }
}
