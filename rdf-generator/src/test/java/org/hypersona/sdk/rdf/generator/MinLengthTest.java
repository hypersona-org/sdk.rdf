package org.hypersona.sdk.rdf.generator;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.json.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.eclipse.rdf4j.model.BNode;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.util.Models;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.model.vocabulary.SHACL;
import org.eclipse.rdf4j.repository.sail.SailRepository;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.eclipse.rdf4j.sail.memory.MemoryStore;
import org.eclipse.rdf4j.sail.shacl.ShaclValidator;
import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.validation.ShapeValidator;
import org.hypersona.sdk.rdf.validation.ErrorKind;
import org.hypersona.sdk.rdf.validation.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * {@code hsd:minLength}: the fewest characters a literal of a property has. The parse model reads it, the validator
 * refuses a shorter literal, and the JSON Schema and the SHACL say it.
 */
class MinLengthTest {

    private static final String PREFIXES = """
            @prefix hsd:  <https://hypersona.org/sdk/domain#> .
            @prefix rdf:  <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
            @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
            @prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
            @prefix ex:   <https://example.org/ontology#> .
            """;
    private static final Resource NODE = Values.iri("urn:note:1");

    @Test
    void theParseModelReadsTheMinimum() {
        assertThat(property("hsd:datatype xsd:string ; hsd:minLength 3").shapes().getFirst().properties().getFirst()
                .minLength()).contains(3);
        assertThat(property("hsd:datatype xsd:string").shapes().getFirst().properties().getFirst().minLength())
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "1.5", "\"three\"", "ex:three", "99999999999", "1, 2"})
    void aMinimumThatIsNotOneNonNegativeIntegerIsAnErrorAndSetsNoBound(String minimum) {
        var ontology = property("hsd:datatype xsd:string ; hsd:minLength " + minimum);

        assertThat(ontology.diagnostics()).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.severity()).isEqualTo(OntologyDiagnostic.Severity.ERROR);
            assertThat(diagnostic.code()).isEqualTo("MIN_LENGTH_INVALID");
            assertThat(diagnostic.message()).contains("hsd:minLength", "'field'", "'Note'");
            assertThat(diagnostic.subjectIri()).isEqualTo("https://example.org/ontology#Note-field");
        });
        assertThat(errors(ontology, "\"\"")).isEmpty();
        assertThat(schemaOf(ontology, "Note").toString()).doesNotContain("minLength");
    }

    @Test
    void theValidatorRefusesAShorterLiteral() {
        var ontology = property("hsd:datatype xsd:string ; hsd:minLength 3");

        assertThat(errors(ontology, "\"abc\"")).isEmpty();
        assertThat(errors(ontology, "\"ab\", \"abcd\"")).singleElement().satisfies(error -> {
            assertThat(error.kind()).isEqualTo(ErrorKind.MIN_LENGTH);
            assertThat(error.path()).isEqualTo("field");
            assertThat(error.message()).isEqualTo("Expected at least 3 characters, found 2");
            assertThat(error.property()).isEqualTo(Values.iri("https://example.org/ontology#Note-field"));
            assertThat(error.focus()).isEqualTo(NODE);
            assertThat(error.value()).isEqualTo(Values.literal("ab"));
        });
    }

    /** A character outside the basic plane is two Java chars and one character, here and in JSON Schema. */
    @Test
    void aCharacterIsACodePoint() {
        var ontology = property("hsd:datatype xsd:string ; hsd:minLength 2");

        assertThat(errors(ontology, "\"\uD83D\uDE00\"")).extracting(ValidationError::message)
                .containsExactly("Expected at least 2 characters, found 1");
        assertThat(errors(ontology, "\"\uD83D\uDE00\uD83D\uDE00\"")).isEmpty();
    }

    @Test
    void aPropertyWithoutAValueIsNotTooShort() {
        assertThat(errors(property("hsd:datatype xsd:string ; hsd:minLength 3"), null)).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "hsd:datatype xsd:string ; hsd:maxCount 1 | {\"type\":\"string\",\"minLength\":3}",
            "hsd:datatype xsd:string | {\"type\":\"array\",\"items\":{\"type\":\"string\",\"minLength\":3}}",
            "hsd:maxCount 1 | {\"type\":\"string\",\"minLength\":3}",
            "hsd:anyValue true ; hsd:maxCount 1 | {\"minLength\":3}",
            "hsd:datatype xsd:anyURI ; hsd:maxCount 1 | {\"type\":\"string\",\"minLength\":3}",
            "hsd:datatype xsd:boolean ; hsd:maxCount 1 | {\"type\":\"boolean\"}",
            "hsd:datatype xsd:double ; hsd:maxCount 1 | {\"type\":\"number\"}",
            "hsd:datatype rdf:JSON ; hsd:maxCount 1 | {}",
            "hsd:uri true ; hsd:maxCount 1 | {\"type\":\"string\",\"format\":\"uri\"}"})
    void theSchemaBoundsTheStringsOfAProperty(String values, String expected) {
        var schema = schemaOf(property(values + " ; hsd:minLength 3"), "Note");

        assertThat(schema.getJsonObject("properties").getJsonObject("field")).hasToString(expected);
    }

    @Test
    void theSchemaBoundsTheTextOfATaggedString() {
        var schema = schemaOf(property("hsd:datatype rdf:langString ; hsd:maxCount 1 ; hsd:minLength 3"), "Note");

        var tagged = schema.getJsonObject("properties").getJsonObject("field").getJsonObject("properties");
        assertThat(tagged.getJsonObject("@value").getInt("minLength")).isEqualTo(3);
        assertThat(tagged.getJsonObject("@language").containsKey("minLength")).isFalse();
    }

    @Test
    void theSchemaBoundsTheStringFormOfAnIntegerWithTwoForms() {
        var schema = schemaOf(property("hsd:datatype xsd:short ; hsd:maxCount 1 ; hsd:minLength 3"), "Note");

        var forms = schema.getJsonObject("properties").getJsonObject("field").getJsonArray("oneOf");
        assertThat(forms.getJsonObject(0).getString("type")).isEqualTo("integer");
        assertThat(forms.getJsonObject(0).containsKey("minLength")).isFalse();
        assertThat(forms.getJsonObject(1).getInt("minLength")).isEqualTo(3);
    }

    @ParameterizedTest(name = "{0} with {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "hsd:datatype xsd:string | \"abc\" | true",
            "hsd:datatype xsd:string | \"ab\" | false",
            "hsd:datatype rdf:langString | \"ab\"@en | false",
            "hsd:datatype xsd:integer | 12 | false",
            "hsd:datatype xsd:integer | 123 | true",
            "hsd:anyValue true | \"ab\" | false",
            "hsd:anyValue true | <a:> | true",
            "hsd:anyValue true | [] | true",
            "rdfs:comment \"untyped\" | \"ab\" | false",
            "rdfs:comment \"untyped\" | <a:> | true",
            "hsd:uri true | <a:> | true",
            "hsd:uri true | \"ab\" | false"})
    void theShaclGivesTheVerdictOfTheValidator(String values, String value, boolean valid) {
        var ontology = property(values + " ; hsd:minLength 3");
        var data = data(value);

        assertThat(ShapeValidator.of(ontology).validate(data, NODE).isValid()).isEqualTo(valid);
        assertThat(shaclConforms(new ShaclGenerator().shapes(ontology), data)).isEqualTo(valid);
    }

    /** What a parent asks of a path holds on a child, also when the child defines the property again. */
    @ParameterizedTest(name = "child has {0}")
    @CsvSource(delimiter = '|', nullValues = "none", value = {
            "none | 3",
            "hsd:datatype xsd:string | 3",
            "hsd:datatype xsd:string ; hsd:minLength 1 | 3",
            "hsd:datatype xsd:string ; hsd:minLength 5 | 5"})
    void aChildKeepsTheMinimumOfItsParent(String redefined, int expected) {
        var ontology = parse("""
                ex:Note a hsd:Shape ; hsd:name "Note" ; hsd:targetClass ex:Note ; hsd:property ex:Note-field .
                ex:Note-field a hsd:Property ; hsd:name "field" ; hsd:path ex:field ; hsd:maxCount 1 ;
                    hsd:datatype xsd:string ; hsd:minLength 3 .
                ex:Quote a hsd:Shape ; hsd:name "Quote" ; hsd:targetClass ex:Quote ; hsd:extends ex:Note .
                """ + (redefined == null ? "" : """
                ex:Quote hsd:property ex:Quote-field .
                ex:Quote-field a hsd:Property ; hsd:name "field" ; hsd:path ex:field ; hsd:maxCount 1 ; %s .
                """.formatted(redefined)));

        var quote = turtle("<urn:note:1> a ex:Quote ; ex:field \"\" .");
        assertThat(ShapeValidator.of(ontology).validate(quote, NODE).errors()).extracting(ValidationError::message)
                .containsExactly("Expected at least " + expected + " characters, found 0");
        assertThat(schemaOf(ontology, "Quote").getJsonObject("properties").getJsonObject("field").getInt("minLength"))
                .isEqualTo(expected);
        assertThat(shaclMinimum(ontology, "Quote")).contains(expected);
        assertThat(shaclMinimum(ontology, "Note")).contains(3);
        assertThat(schemaOf(ontology, "Note").getJsonObject("properties").getJsonObject("field").getInt("minLength"))
                .isEqualTo(3);
    }

    /** A property of the same name on another path is another property. */
    @Test
    void aChildThatPutsTheNameOnAnotherPathDoesNotKeepTheMinimum() {
        var ontology = parse("""
                ex:Note a hsd:Shape ; hsd:name "Note" ; hsd:targetClass ex:Note ; hsd:property ex:Note-field .
                ex:Note-field a hsd:Property ; hsd:name "field" ; hsd:path ex:field ; hsd:minLength 3 .
                ex:Quote a hsd:Shape ; hsd:name "Quote" ; hsd:targetClass ex:Quote ; hsd:extends ex:Note ;
                    hsd:property ex:Quote-field .
                ex:Quote-field a hsd:Property ; hsd:name "field" ; hsd:path ex:other .
                """);

        assertThat(ShapeValidator.of(ontology).validate(turtle("<urn:note:1> a ex:Quote ; ex:other \"\" ."), NODE)
                .errors()).isEmpty();
    }

    private static List<ValidationError> errors(ParsedOntology ontology, String values) {
        return ShapeValidator.of(ontology).validate(data(values), NODE).errors();
    }

    private static Model data(String values) {
        return turtle("<urn:note:1> a ex:Note " + (values == null ? "" : "; ex:field " + values) + " .");
    }

    private static JsonObject schemaOf(ParsedOntology ontology, String shape) {
        return new JsonSchemaGenerator().schemas(ontology, JsonSchemaGenerator.Bundling.SELF_CONTAINED)
                .get(Values.iri("https://example.org/ontology#" + shape));
    }

    private static Optional<Integer> shaclMinimum(ParsedOntology ontology, String shape) {
        var model = new ShaclGenerator().shapes(ontology);
        return Models.getPropertyResource(model, Values.iri("https://example.org/ontology#" + shape), SHACL.PROPERTY)
                .filter(BNode.class::isInstance)
                .flatMap(property -> Models.getPropertyLiteral(model, property, SHACL.MIN_LENGTH))
                .map(literal -> literal.integerValue().intValueExact());
    }

    private static boolean shaclConforms(Model shapes, Model data) {
        var shapesSail = new MemoryStore();
        var dataSail = new MemoryStore();
        load(shapesSail, shapes);
        load(dataSail, data);
        try {
            var validator = (ShaclValidator.BuilderWithShapes) ShaclValidator.builder().withShapes(shapesSail)
                    .setRdfsSubClassReasoning(false);
            return validator.build().validate(dataSail).conforms();
        } finally {
            shapesSail.shutDown();
            dataSail.shutDown();
        }
    }

    private static void load(MemoryStore sail, Model model) {
        try (var connection = new SailRepository(sail).getConnection()) {
            connection.add(model);
        }
    }

    private static ParsedOntology property(String values) {
        return parse("""
                ex:Note a hsd:Shape ; hsd:name "Note" ; hsd:targetClass ex:Note ; hsd:property ex:Note-field .
                ex:Note-field a hsd:Property ; hsd:name "field" ; hsd:path ex:field ; %s .
                """.formatted(values));
    }

    private static ParsedOntology parse(String shapes) {
        try {
            return new OntologyParser().parse(
                    new ByteArrayInputStream((PREFIXES + shapes).getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE,
                    "https://example.org/");
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static Model turtle(String body) {
        try {
            return Rio.parse(new StringReader(PREFIXES + body), "", RDFFormat.TURTLE);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
