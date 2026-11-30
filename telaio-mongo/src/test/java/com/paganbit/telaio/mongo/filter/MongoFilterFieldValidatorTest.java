package com.paganbit.telaio.mongo.filter;

import com.paganbit.telaio.core.exception.DalInvalidFilterException;
import com.turkraft.springfilter.parser.node.FieldNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.DocumentReference;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MongoFilterFieldValidator} on an empty mapping context: the paths accepted and
 * rejected.
 */
class MongoFilterFieldValidatorTest {

    private final MongoFilterFieldValidator validator = new MongoFilterFieldValidator(new MongoMappingContext());

    @ParameterizedTest
    @ValueSource(strings = {
        "id", "name", "address.city", "lines.amount", "tags",
        "attributes", "attributes.color", "attributes.color.shade",
        "payload", "payload.kind", "payload.nested.level", "events.type",
        "owner", "owner.$id", "owner.$ref", "owner.$db", "parent", "parent.$id"
    })
    void validate_acceptsPersistentPaths(String path) {
        assertThatCode(() -> validator.validate(new FieldNode(path), Doc.class)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "nope", "address.nope", "label", "lines.subtotal",   // unknown or not stored
        "name.length", "tags.size",                           // a segment on a simple property
        "owner.name", "owner.$id.x", "owner.$x",              // a reference is never dereferenced
        "attributes.$id", "payload.$x"                        // a dynamic key must not look like an operator
    })
    void validate_rejectsNonPersistentPaths(String path) {
        FieldNode field = new FieldNode(path);

        assertThatThrownBy(() -> validator.validate(field, Doc.class))
            .isInstanceOf(DalInvalidFilterException.class);
    }

    @SuppressWarnings("unused")
    static class Doc {

        @Id
        private String id;

        @Nullable
        private String name;

        @Nullable
        private Address address;

        @Nullable
        private List<Line> lines;

        @Nullable
        private List<String> tags;

        @Nullable
        private Map<String, String> attributes;

        @Nullable
        private Object payload;

        @Nullable
        private List<Map<String, Object>> events;

        @DBRef
        @Nullable
        private Owner owner;

        @DocumentReference
        @Nullable
        private Doc parent;

        public @Nullable String getLabel() {
            return name;
        }
    }

    @SuppressWarnings("unused")
    static class Address {

        @Nullable
        private String city;
    }

    @SuppressWarnings("unused")
    static class Line {

        private double amount;

        public double getSubtotal() {
            return amount;
        }
    }

    @SuppressWarnings("unused")
    static class Owner {

        @Id
        private String id;

        @Nullable
        private String name;
    }
}
