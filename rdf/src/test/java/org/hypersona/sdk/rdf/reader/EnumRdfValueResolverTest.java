package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hypersona.sdk.rdf.reader.annotations.RdfEnum;
import org.hypersona.sdk.rdf.reader.annotations.RdfValue;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

class EnumRdfValueResolverTest {

    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

    @RdfEnum("http://example.org/status/")
    public enum StatusWithNamespace {
        ACTIVE, INACTIVE
    }

    public enum StatusWithRdfValue {
        @RdfValue("http://example.org/status/active")
        ACTIVE,
        @RdfValue("http://example.org/status/inactive")
        INACTIVE
    }

    @RdfEnum("http://example.org/priority/")
    public enum PriorityWithOverride {
        LOW,
        MEDIUM,
        @RdfValue("http://example.org/custom/high-priority")
        HIGH
    }

    public enum NotAnRdfEnum {
        VALUE_A, VALUE_B
    }

    @Nested
    class IsRdfEnum {

        @Test
        void returnsTrueForEnumWithRdfEnumAnnotation() {
            assertTrue(EnumRdfValueResolver.isRdfEnum(StatusWithNamespace.class));
        }

        @Test
        void returnsTrueForEnumWithRdfValueAnnotations() {
            assertTrue(EnumRdfValueResolver.isRdfEnum(StatusWithRdfValue.class));
        }

        @Test
        void returnsTrueForEnumWithBothAnnotations() {
            assertTrue(EnumRdfValueResolver.isRdfEnum(PriorityWithOverride.class));
        }

        @Test
        void returnsFalseForEnumWithoutAnnotations() {
            assertFalse(EnumRdfValueResolver.isRdfEnum(NotAnRdfEnum.class));
        }

        @Test
        void returnsFalseForNonEnumClass() {
            assertFalse(EnumRdfValueResolver.isRdfEnum(String.class));
        }
    }

    @Nested
    class FromIri {

        @Test
        void resolvesEnumFromNamespaceDerivedIri() {
            var result = EnumRdfValueResolver.fromIri(StatusWithNamespace.class, "http://example.org/status/ACTIVE");
            assertThat(result, is(StatusWithNamespace.ACTIVE));
        }

        @Test
        void resolvesEnumFromExplicitRdfValue() {
            var result = EnumRdfValueResolver.fromIri(StatusWithRdfValue.class, "http://example.org/status/active");
            assertThat(result, is(StatusWithRdfValue.ACTIVE));
        }

        @Test
        void resolvesOverriddenConstant() {
            var result = EnumRdfValueResolver.fromIri(PriorityWithOverride.class, "http://example.org/custom/high-priority");
            assertThat(result, is(PriorityWithOverride.HIGH));
        }

        @Test
        void resolvesNonOverriddenConstant() {
            var result = EnumRdfValueResolver.fromIri(PriorityWithOverride.class, "http://example.org/priority/LOW");
            assertThat(result, is(PriorityWithOverride.LOW));
        }

        @Test
        void returnsNullForNullIri() {
            var result = EnumRdfValueResolver.fromIri(StatusWithNamespace.class, null);
            assertThat(result, is(nullValue()));
        }

        @Test
        void throwsForUnknownIri() {
            assertThrows(IllegalArgumentException.class,
                    () -> EnumRdfValueResolver.fromIri(StatusWithNamespace.class, "http://example.org/unknown"));
        }
    }

    @Nested
    class ToIri {

        @Test
        void convertsNamespaceDerivedEnum() {
            IRI result = EnumRdfValueResolver.toIri(StatusWithNamespace.ACTIVE);
            assertThat(result, is(equalTo(VF.createIRI("http://example.org/status/ACTIVE"))));
        }

        @Test
        void convertsExplicitRdfValueEnum() {
            IRI result = EnumRdfValueResolver.toIri(StatusWithRdfValue.INACTIVE);
            assertThat(result, is(equalTo(VF.createIRI("http://example.org/status/inactive"))));
        }

        @Test
        void convertsOverriddenConstant() {
            IRI result = EnumRdfValueResolver.toIri(PriorityWithOverride.HIGH);
            assertThat(result, is(equalTo(VF.createIRI("http://example.org/custom/high-priority"))));
        }

        @Test
        void convertsNonOverriddenConstant() {
            IRI result = EnumRdfValueResolver.toIri(PriorityWithOverride.MEDIUM);
            assertThat(result, is(equalTo(VF.createIRI("http://example.org/priority/MEDIUM"))));
        }

        @Test
        void throwsForEnumWithoutMapping() {
            assertThrows(IllegalArgumentException.class,
                    () -> EnumRdfValueResolver.toIri(NotAnRdfEnum.VALUE_A));
        }
    }
}
