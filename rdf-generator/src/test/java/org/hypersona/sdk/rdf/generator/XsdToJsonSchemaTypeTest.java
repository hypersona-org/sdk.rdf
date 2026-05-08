package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class XsdToJsonSchemaTypeTest {

    record TypeAssertion(String type, String format, Integer minimum) {}

    static Stream<Arguments> recognisedDatatypes() {
        return Stream.of(
                Arguments.of(HsdVocabulary.XSD_STRING, new TypeAssertion("string", null, null)),
                Arguments.of(HsdVocabulary.XSD_INTEGER, new TypeAssertion("integer", null, null)),
                Arguments.of(HsdVocabulary.XSD_INT, new TypeAssertion("integer", null, null)),
                Arguments.of(HsdVocabulary.XSD_NON_NEGATIVE_INTEGER,
                        new TypeAssertion("integer", null, 0)),
                Arguments.of(HsdVocabulary.XSD_BOOLEAN, new TypeAssertion("boolean", null, null)),
                Arguments.of(HsdVocabulary.XSD_DATE_TIME,
                        new TypeAssertion("string", "date-time", null)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("recognisedDatatypes")
    void recognisedDatatypeMapsAsExpected(String iri, TypeAssertion expected) {
        var schema = XsdToJsonSchemaType.schemaFor(iri);
        assertThat(schema.getType()).isEqualTo(expected.type());
        assertThat(schema.getFormat()).isEqualTo(expected.format());
        assertThat(schema.getMinimum()).isEqualTo(expected.minimum());
    }

    @Test
    void nullDatatypeFallsBackToString() {
        var schema = XsdToJsonSchemaType.schemaFor(null);
        assertThat(schema.getType()).isEqualTo("string");
        assertThat(schema.getFormat()).isNull();
    }

    @Test
    void unrecognisedDatatypeFallsBackToString() {
        var schema = XsdToJsonSchemaType.schemaFor("http://www.w3.org/2001/XMLSchema#double");
        assertThat(schema.getType()).isEqualTo("string");
        assertThat(schema.getFormat()).isNull();
    }
}
