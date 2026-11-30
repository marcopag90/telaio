package com.paganbit.telaio.openapi.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties of telaio-openapi, bound to the {@code telaio.openapi} prefix.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@ConfigurationProperties("telaio.openapi")
@Validated
public class TelaioOpenApiProperties {

    /**
     * Whether the operations of each DAL are generated.
     */
    private boolean enabled = true;

    /**
     * Whether an example filter, derived from the fields of the entity, is attached to the {@code q}
     * parameter.
     */
    private boolean includeExamples = false;

    /**
     * Whether the operations of each DAL are tagged with its name; otherwise they share the {@code DAL}
     * tag.
     */
    private boolean tagPerDal = true;

    /**
     * Returns whether the operations of each DAL are generated.
     *
     * @return {@code true} to generate them, the default
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether the operations of each DAL are generated.
     *
     * @param enabled {@code true} to generate them
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns whether an example filter is attached to the {@code q} parameter.
     *
     * @return {@code true} to attach an example, {@code false} by default
     */
    public boolean isIncludeExamples() {
        return includeExamples;
    }

    /**
     * Sets whether an example filter is attached to the {@code q} parameter.
     *
     * @param includeExamples {@code true} to attach an example
     */
    public void setIncludeExamples(boolean includeExamples) {
        this.includeExamples = includeExamples;
    }

    /**
     * Returns whether the operations of each DAL are tagged with its name.
     *
     * @return {@code true} to tag per DAL, the default
     */
    public boolean isTagPerDal() {
        return tagPerDal;
    }

    /**
     * Sets whether the operations of each DAL are tagged with its name.
     *
     * @param tagPerDal {@code true} to tag per DAL
     */
    public void setTagPerDal(boolean tagPerDal) {
        this.tagPerDal = tagPerDal;
    }
}
