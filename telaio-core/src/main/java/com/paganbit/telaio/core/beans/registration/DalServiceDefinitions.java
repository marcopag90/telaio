package com.paganbit.telaio.core.beans.registration;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.core.registry.DalDefinitionEntry;

/**
 * Builds the {@link DalDefinitionEntry} of a {@link DalService}-annotated bean.
 *
 * @author Marco Pagan
 * @since 3.0.0
 */
final class DalServiceDefinitions {

    private DalServiceDefinitions() {
    }

    /**
     * Creates the entry of the given bean.
     *
     * @param definition the annotation found on the bean's user class
     * @param dalClass   the user-declared class of the bean
     * @return the entry
     */
    static DalDefinitionEntry entryOf(DalService definition, Class<? extends Dal<?, ?>> dalClass) {
        return new DalDefinitionEntry(definition.name(), dalClass, definition.internal());
    }
}
