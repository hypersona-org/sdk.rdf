package org.hypersona.sdk.rdf.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.eclipse.rdf4j.model.util.Models;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.ontology.SearchUse;
import org.hypersona.sdk.rdf.generator.validation.SearchMarks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** {@code hsd:searchable}: how a property is searched. It is read and checked, and changes no generated artefact. */
class SearchableTest {

    @Test
    void theParseModelReadsHowAPropertyIsSearched() {
        assertThat(field("hsd:datatype xsd:string ; hsd:searchable \"text\"").searchable()).contains(SearchUse.TEXT);
        assertThat(field("hsd:datatype rdf:langString ; hsd:searchable \"text\"").searchable())
                .contains(SearchUse.TEXT);
        assertThat(field("hsd:datatype xsd:string").searchable()).isEmpty();
        assertThat(field("hsd:datatype xsd:string").searchableProblem()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"hsd:datatype xsd:string", "hsd:datatype xsd:boolean", "hsd:datatype xsd:integer",
            "hsd:datatype xsd:date", "hsd:uri true", "hsd:enumeration ex:Size"})
    void aPlainValueALinkAndAChoiceCanBeFoundByValue(String values) {
        assertThat(field(values + " ; hsd:searchable \"value\"").searchable()).contains(SearchUse.VALUE);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "hsd:datatype xsd:string ; hsd:searchable true | is \"value\" or \"text\"",
            "hsd:datatype xsd:string ; hsd:searchable \"Text\" | is \"value\" or \"text\"",
            "hsd:datatype xsd:string ; hsd:searchable ex:text | is \"value\" or \"text\"",
            "hsd:datatype xsd:string ; hsd:searchable \"text\", \"value\" | more than once",
            "hsd:datatype xsd:dateTime ; hsd:searchable \"text\" | not text",
            "hsd:searchable \"text\" | not text",
            "hsd:uri true ; hsd:searchable \"text\" | not text",
            "hsd:enumeration ex:Size ; hsd:searchable \"text\" | not text",
            "hsd:nodeShape ex:Other ; hsd:searchable \"value\" | only a property with plain values",
            "hsd:oneOf ex:Other ; hsd:searchable \"value\" | only a property with plain values",
            "hsd:anyValue true ; hsd:searchable \"value\" | only a property with plain values",
            "hsd:datatype rdf:JSON ; hsd:searchable \"value\" | only a property with plain values"})
    void aMarkThatCannotWorkIsAProblemAndIsNotRead(String values, String reason) {
        var ontology = property(values);

        assertThat(ontology.shapes().getFirst().properties().getFirst().searchable()).isEmpty();
        assertThat(SearchMarks.problems(ontology)).singleElement().satisfies(problem -> {
            assertThat(problem.severity()).isEqualTo(OntologyDiagnostic.Severity.WARNING);
            assertThat(problem.code()).isEqualTo("SEARCHABLE_INVALID");
            assertThat(problem.message()).contains("'field'", "'Note'", reason);
            assertThat(problem.subjectIri()).isEqualTo("https://example.org/ontology#Note-field");
        });
    }

    /** A reader that refuses a package with diagnostics must keep loading a version stored with such a mark. */
    @Test
    void theParserDoesNotReportAMarkThatCannotWork() {
        assertThat(property("hsd:uri true ; hsd:searchable \"text\"").diagnostics()).isEmpty();
    }

    @Test
    void onePathOfAShapeHasOneUse() {
        var twice = """
                ex:Note a hsd:Shape ; hsd:name "Note" ; hsd:property ex:Note-title, ex:Note-label .
                ex:Note-title a hsd:Property ; hsd:name "title" ; hsd:path ex:title ; hsd:datatype xsd:string ;
                    hsd:searchable "text" .
                ex:Note-label a hsd:Property ; hsd:name "label" ; hsd:path ex:title ; hsd:datatype xsd:string ;
                    hsd:searchable "%s" .
                """;

        assertThat(SearchMarks.problems(parse(twice.formatted("text")))).isEmpty();
        assertThat(SearchMarks.problems(parse(twice.formatted("value")))).singleElement().satisfies(problem -> {
            assertThat(problem.code()).isEqualTo("SEARCHABLE_TWO_USES");
            assertThat(problem.targetIri()).isEqualTo("https://example.org/ontology#title");
        });
    }

    @Test
    void aMarkChangesNoSchemaNoContextAndNoShacl() {
        var plain = property("hsd:datatype xsd:string");
        var marked = property("hsd:datatype xsd:string ; hsd:searchable \"text\"");

        assertThat(new JsonSchemaGenerator().schemas(marked, JsonSchemaGenerator.Bundling.SELF_CONTAINED))
                .isEqualTo(new JsonSchemaGenerator().schemas(plain, JsonSchemaGenerator.Bundling.SELF_CONTAINED));
        assertThat(new JsonLdContextGenerator().contexts(marked)).isEqualTo(new JsonLdContextGenerator().contexts(plain));
        assertThat(Models.isomorphic(new ShaclGenerator().shapes(marked), new ShaclGenerator().shapes(plain))).isTrue();
    }

    private static HsdPropertyDef field(String values) {
        return property(values).shapes().getFirst().properties().getFirst();
    }

    private static ParsedOntology property(String values) {
        return parse("""
                ex:Note a hsd:Shape ; hsd:name "Note" ; hsd:targetClass ex:Note ; hsd:property ex:Note-field .
                ex:Note-field a hsd:Property ; hsd:name "field" ; hsd:path ex:field ; %s .
                """.formatted(values));
    }

    private static ParsedOntology parse(String shapes) {
        try {
            return new OntologyParser().parse(new ByteArrayInputStream(("""
                    @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                    @prefix rdf:  <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                    @prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
                    @prefix ex:   <https://example.org/ontology#> .
                    """ + shapes).getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE, "https://example.org/");
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
