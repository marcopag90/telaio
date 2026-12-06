package com.paganbit.telaio.jpa.sort;

import com.paganbit.telaio.core.exception.DalInvalidSortException;
import jakarta.persistence.metamodel.*;

import java.util.Arrays;
import java.util.Iterator;

/**
 * Checks that a sort property path addresses a persistent, orderable attribute of the JPA metamodel.
 *
 * <p>Paths are walked through managed types; collections are unwrapped to their element type. A
 * {@code Map} attribute, a collection itself, and anything following a basic attribute cannot be ordered
 * by.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public final class JpaSortPropertyValidator {

    private JpaSortPropertyValidator() {
    }

    /**
     * Validates one sort property path.
     *
     * @param path the dot-notation property path, in Java property names
     * @param root the metamodel type the path is rooted at
     * @throws DalInvalidSortException when a segment does not address a persistent attribute, or the
     *                                 attribute cannot be ordered by
     */
    public static void validate(String path, ManagedType<?> root) {
        Iterator<String> segments = Arrays.asList(path.split("\\.")).iterator();
        ManagedType<?> current = root;
        while (segments.hasNext()) {
            String segment = segments.next();
            if (current == null) {
                // A previous segment resolved to a basic attribute: nothing can follow it.
                throw DalInvalidSortException.unknownProperty(segment, path);
            }
            Attribute<?, ?> attribute = attribute(current, segment, path);
            Type<?> type;
            switch (attribute) {
                // PropertyPath has no key/value vocabulary: a Map attribute is never sortable.
                case MapAttribute<?, ?, ?> ignored -> throw DalInvalidSortException.notSortable(path);
                case PluralAttribute<?, ?, ?> plural -> {
                    if (!segments.hasNext()) {
                        // Nothing to order a collection itself by.
                        throw DalInvalidSortException.notSortable(path);
                    }
                    type = plural.getElementType();
                }
                case SingularAttribute<?, ?> singular -> type = singular.getType();
                // Neither singular nor plural: fail closed, nothing Spring Data could order by.
                default -> throw DalInvalidSortException.notSortable(path);
            }
            current = type instanceof ManagedType<?> managed ? managed : null;
        }
    }

    private static Attribute<?, ?> attribute(ManagedType<?> type, String name, String path) {
        try {
            return type.getAttribute(name);
        } catch (IllegalArgumentException unknown) {
            // No subtype fallback: Spring Data's PropertyPath resolves against the root Java type,
            // so a subtype attribute would still fail while the query is built.
            throw DalInvalidSortException.unknownProperty(name, path);
        }
    }
}
