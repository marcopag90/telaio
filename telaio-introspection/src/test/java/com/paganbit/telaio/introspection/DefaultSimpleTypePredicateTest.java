package com.paganbit.telaio.introspection;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link DefaultSimpleTypePredicate}: the built-in classification, contributed types per
 * instance, and null.
 */
class DefaultSimpleTypePredicateTest {

    private DefaultSimpleTypePredicate predicate;

    @BeforeEach
    void setUp() {
        predicate = new DefaultSimpleTypePredicate();
    }

    @Test
    void test_withNull_isFalse() {
        assertFalse(predicate.test(null));
    }

    @Test
    void test_withArrayTypes_isTrue() {
        assertTrue(predicate.test(int[].class));
        assertTrue(predicate.test(String[].class));
        assertTrue(predicate.test(Object[].class));
    }

    @Test
    void test_withPrimitiveTypes_isTrue() {
        assertTrue(predicate.test(int.class));
        assertTrue(predicate.test(boolean.class));
        assertTrue(predicate.test(char.class));
        assertTrue(predicate.test(double.class));
    }

    @Test
    void test_withEnumTypes_isTrue() {
        assertTrue(predicate.test(TestEnum.class));
    }

    @Test
    void test_withBaseTypes_isTrue() {
        assertTrue(predicate.test(Boolean.class));
        assertTrue(predicate.test(Character.class));
        assertTrue(predicate.test(String.class));
        assertTrue(predicate.test(UUID.class));
        assertTrue(predicate.test(Optional.class));
    }

    @Test
    void test_withNumberTypes_isTrue() {
        assertTrue(predicate.test(Integer.class));
        assertTrue(predicate.test(Long.class));
        assertTrue(predicate.test(Double.class));
        assertTrue(predicate.test(Float.class));
        assertTrue(predicate.test(Byte.class));
        assertTrue(predicate.test(Short.class));
        assertTrue(predicate.test(BigDecimal.class));
        assertTrue(predicate.test(BigInteger.class));
    }

    @Test
    void test_withDateAndTemporalTypes_isTrue() {
        assertTrue(predicate.test(Date.class));
        assertTrue(predicate.test(java.sql.Date.class));
        assertTrue(predicate.test(java.sql.Timestamp.class));
        assertTrue(predicate.test(Instant.class));
        assertTrue(predicate.test(LocalDate.class));
        assertTrue(predicate.test(LocalTime.class));
        assertTrue(predicate.test(LocalDateTime.class));
        assertTrue(predicate.test(ZonedDateTime.class));
        assertTrue(predicate.test(OffsetTime.class));
        assertTrue(predicate.test(OffsetDateTime.class));
    }

    @Test
    void test_withCollectionTypes_isTrue() {
        assertTrue(predicate.test(List.class));
        assertTrue(predicate.test(ArrayList.class));
        assertTrue(predicate.test(Set.class));
        assertTrue(predicate.test(HashSet.class));
    }

    @Test
    void test_withMapTypes_isTrue() {
        assertTrue(predicate.test(Map.class));
        assertTrue(predicate.test(HashMap.class));
        assertTrue(predicate.test(TreeMap.class));
    }

    @Test
    void test_withContributedTypes_isTrueOnlyForThatInstance() {
        var withContribution = new DefaultSimpleTypePredicate(Set.of(ContributedType.class));

        assertTrue(withContribution.test(ContributedType.class));
        // Contributions are per-instance: the default predicate stays agnostic.
        assertFalse(predicate.test(ContributedType.class));
    }

    @Test
    void test_withComplexTypes_isFalse() {
        assertFalse(predicate.test(Object.class));
        assertFalse(predicate.test(DefaultSimpleTypePredicateTest.class));
        assertFalse(predicate.test(ComplexType.class));
    }

    // Helper classes and enums for testing
    private enum TestEnum {
        VALUE1, VALUE2
    }

    private static class ComplexType {
    }

    private static class ContributedType {
    }
}
