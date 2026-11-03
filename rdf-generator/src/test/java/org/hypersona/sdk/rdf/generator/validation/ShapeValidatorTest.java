package org.hypersona.sdk.rdf.generator.validation;

import jakarta.json.Json;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.JsonLdContextGenerator;
import org.hypersona.sdk.rdf.generator.OntologyParser;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.validation.ErrorKind;
import org.hypersona.sdk.rdf.validation.ValidationError;
import org.hypersona.sdk.rdf.validation.ValidationResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;

import static org.assertj.core.api.Assertions.assertThat;

class ShapeValidatorTest {

    private static final String TODO = "https://shapehub.hypersona.org/todo/1.0.0#";
    private static final String PREFIXES = """
            @prefix schema: <https://schema.org/> .
            @prefix todo: <%s> .
            @prefix ex: <https://example.org/ontology#> .
            @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
            """.formatted(TODO);
    private static final String GOOD_TODO = """
            <urn:todo:1> a schema:Action ;
                schema:name "Buy milk" ;
                schema:endTime "2026-11-05T10:00:00Z"^^xsd:dateTime ;
                schema:actionStatus todo:status_open ;
                schema:agent <https://example.com/people/ada> ;
                schema:result <urn:checklist:1> .
            <urn:checklist:1> a todo:Checklist ;
                schema:name "Groceries" ;
                schema:itemListElement "milk", "eggs" .
            """;
    private static final IRI TODO_1 = Values.iri("urn:todo:1");

    private static ParsedOntology todo;
    private static ShapeValidator validator;

    @BeforeAll
    static void parse() throws IOException {
        todo = ontology("/todo-ontology.ttl");
        validator = ShapeValidator.of(todo);
    }

    @Test
    void conformingTodoIsValid() {
        assertThat(validator.validate(turtle(GOOD_TODO), TODO_1).isValid()).isTrue();
    }

    @Test
    void missingRequiredValueIsMissing() {
        var error = onlyError(validator.validate(turtle(GOOD_TODO.replace("schema:name \"Buy milk\" ;", "")), TODO_1));

        assertThat(error.kind()).isEqualTo(ErrorKind.MISSING);
        assertThat(error.path()).isEqualTo("name");
        IRI property = error.property();
        assertThat(property).isEqualTo(Values.iri(TODO + "TodoShape_name"));
        assertThat(error.focus()).isEqualTo(TODO_1);
        assertThat(error.value()).isNull();
    }

    @Test
    void tooManyValuesIsCardinality() {
        var error = onlyError(validator.validate(turtle(GOOD_TODO.replace("\"Buy milk\"", "\"Buy milk\", \"Buy oat milk\"")), TODO_1));

        assertThat(error.kind()).isEqualTo(ErrorKind.CARDINALITY);
        assertThat(error.path()).isEqualTo("name");
        assertThat(error.property()).isEqualTo(Values.iri(TODO + "TodoShape_name"));
    }

    @Test
    void literalOfAnotherDatatypeIsDatatype() {
        var error = onlyError(validator.validate(turtle(GOOD_TODO.replace("^^xsd:dateTime", "")), TODO_1));

        assertThat(error.kind()).isEqualTo(ErrorKind.DATATYPE);
        assertThat(error.path()).isEqualTo("due");
        assertThat(error.value()).isEqualTo(Values.literal("2026-11-05T10:00:00Z"));
    }

    @Test
    void illFormedLexicalValueIsUnparseable() {
        var error = onlyError(validator.validate(turtle(GOOD_TODO.replace("\"2026-11-05T10:00:00Z\"", "\"tomorrow\"")), TODO_1));

        assertThat(error.kind()).isEqualTo(ErrorKind.UNPARSEABLE);
        assertThat(error.path()).isEqualTo("due");
    }

    @Test
    void iriOutsideTheEnumerationIsNotInEnumeration() {
        var error = onlyError(validator.validate(turtle(GOOD_TODO.replace("todo:status_open", "todo:status_bogus")), TODO_1));

        assertThat(error.kind()).isEqualTo(ErrorKind.NOT_IN_ENUMERATION);
        assertThat(error.path()).isEqualTo("status");
        assertThat(error.value()).isEqualTo(Values.iri(TODO + "status_bogus"));
    }

    @Test
    void literalForAnIriPropertyIsNotAnIri() {
        var error = onlyError(validator.validate(turtle(GOOD_TODO.replace("<https://example.com/people/ada>", "\"not an iri\"")), TODO_1));

        assertThat(error.kind()).isEqualTo(ErrorKind.NOT_AN_IRI);
        assertThat(error.path()).isEqualTo("assignee");
        assertThat(error.property()).isEqualTo(Values.iri(TODO + "TodoShape_assignee"));
    }

    @Test
    void nestedNodeIsCheckedAgainstItsNodeShape() {
        var error = onlyError(validator.validate(turtle(GOOD_TODO.replace("schema:name \"Groceries\" ;", "")), TODO_1));

        assertThat(error.kind()).isEqualTo(ErrorKind.MISSING);
        assertThat(error.path()).isEqualTo("checklist.title");
        assertThat(error.focus()).isEqualTo(Values.iri("urn:checklist:1"));
    }

    @Test
    void childShapeEnforcesInheritedProperties() {
        var urgent = turtle("""
                <urn:todo:2> a todo:UrgentTodo ;
                    todo:reminderAt "2026-11-04T09:00:00Z"^^xsd:dateTime .
                """);

        var error = onlyError(validator.validate(urgent, Values.iri("urn:todo:2")));

        assertThat(error.kind()).isEqualTo(ErrorKind.MISSING);
        assertThat(error.path()).isEqualTo("name");
    }

    @Test
    void focusWithoutAShapeIsMissingItsType() {
        var error = onlyError(validator.validate(turtle("<urn:x:1> a schema:Thing ."), Values.iri("urn:x:1")));

        assertThat(error.kind()).isEqualTo(ErrorKind.MISSING);
        assertThat(error.focus()).isEqualTo(Values.iri("urn:x:1"));
    }

    @Test
    void reportsEveryProblemAtOnce() {
        var bad = GOOD_TODO
                .replace("schema:name \"Buy milk\" ;", "")
                .replace("todo:status_open", "todo:status_bogus")
                .replace("\"2026-11-05T10:00:00Z\"", "\"tomorrow\"");

        var kinds = validator.validate(turtle(bad), TODO_1).errors().stream().map(ValidationError::kind).toList();

        assertThat(kinds).containsExactlyInAnyOrder(ErrorKind.MISSING, ErrorKind.NOT_IN_ENUMERATION, ErrorKind.UNPARSEABLE);
    }

    @Nested
    class WithGeneratedContext {

        @Test
        void plainJsonTodoValidates() {
            var model = jsonLd("""
                    {"@id": "urn:todo:1", "@type": "Todo", "name": "Buy milk", "due": "2026-11-05T10:00:00Z",
                     "status": "OPEN", "assignee": "https://example.com/people/ada",
                     "checklist": {"@id": "urn:checklist:1", "@type": "Checklist", "title": "Groceries", "items": ["milk"]}}""");

            assertThat(validator.validate(model, TODO_1).isValid()).isTrue();
        }

        @Test
        void plainJsonTodoWithoutNameNamesTheProperty() {
            var model = jsonLd("""
                    {"@id": "urn:todo:1", "@type": "Todo", "due": "2026-11-05T10:00:00Z", "status": "OPEN"}""");

            var error = onlyError(validator.validate(model, TODO_1));
            assertThat(error.kind()).isEqualTo(ErrorKind.MISSING);
            assertThat(error.path()).isEqualTo("name");
        }

        @Test
        void embeddedChecklistValidatesWithTheTodoContextAlone() {
            var todoContext = new JsonLdContextGenerator().contexts(todo).get(Values.iri(TODO + "TodoShape"));
            var json = Json.createObjectBuilder(Json.createReader(new StringReader("""
                    {"@id": "urn:todo:1", "@type": "Todo", "name": "Buy milk",
                     "checklist": {"@id": "urn:checklist:1", "@type": "Checklist", "title": "Groceries", "items": ["milk"]}}""")).readObject())
                    .add("@context", todoContext.get("@context"))
                    .build();
            var model = new JsonLdToRdfConverter(null).toRdf4jModel(json.toString());

            assertThat(model.filter(Values.iri("urn:checklist:1"), Values.iri("https://schema.org/name"), null)).hasSize(1);
            assertThat(validator.validate(model, TODO_1).isValid()).isTrue();
        }

        private Model jsonLd(String document) {
            var contexts = new JsonLdContextGenerator().contexts(todo);
            var context = Json.createArrayBuilder();
            contexts.values().forEach(c -> context.add(c.get("@context")));
            var json = Json.createObjectBuilder(Json.createReader(new StringReader(document)).readObject())
                    .add("@context", context)
                    .build();
            return new JsonLdToRdfConverter(null).toRdf4jModel(json.toString());
        }
    }

    @Nested
    class OneOf {

        private final ShapeValidator unions = ShapeValidator.of(ontology("/union-ontology.ttl"));
        private final IRI collection = Values.iri("urn:collection:1");

        @Test
        void valueOfEitherPermittedShapeIsValid() {
            var data = turtle("""
                    <urn:collection:1> a ex:Collection ; ex:items <urn:c:1>, <urn:d:1> .
                    <urn:c:1> a ex:Container ; ex:label "inbox" .
                    <urn:d:1> a ex:DataResource ; ex:size 42 .
                    """);

            assertThat(unions.validate(data, collection).isValid()).isTrue();
        }

        @Test
        void valueOfAnotherTypeIsInvalidSubproxy() {
            var data = turtle("""
                    <urn:collection:1> a ex:Collection ; ex:items <urn:o:1> .
                    <urn:o:1> a ex:Other .
                    """);

            var error = onlyError(unions.validate(data, collection));
            assertThat(error.kind()).isEqualTo(ErrorKind.INVALID_SUBPROXY);
            assertThat(error.path()).isEqualTo("items");
            assertThat(error.value()).isEqualTo(Values.iri("urn:o:1"));
        }

        @Test
        void permittedMemberIsCheckedAgainstItsShape() {
            var data = turtle("""
                    <urn:collection:1> a ex:Collection ; ex:items <urn:c:1> .
                    <urn:c:1> a ex:Container .
                    """);

            var error = onlyError(unions.validate(data, collection));
            assertThat(error.kind()).isEqualTo(ErrorKind.MISSING);
            assertThat(error.path()).isEqualTo("items.label");
        }

        @Test
        void derivedIntegerTypeWithinRangeSatisfiesInteger() {
            var data = turtle("""
                    <urn:collection:1> a ex:Collection ; ex:items <urn:d:1> .
                    <urn:d:1> a ex:DataResource ; ex:size "5"^^xsd:int .
                    """);

            assertThat(unions.validate(data, collection).isValid()).isTrue();
        }
    }

    @Nested
    class EdgeCases {

        private final ShapeValidator edges = ShapeValidator.of(ontology("/edge-ontology.ttl"));

        @Test
        void reportsWrongValueKindsAndTooFewValues() {
            var data = turtle("""
                    @prefix edge: <https://example.org/edge#> .
                    <urn:e:1> a edge:Edge ;
                        edge:tag "one" ;
                        edge:status "on" ;
                        edge:child "a literal" ;
                        edge:member "a literal" ;
                        edge:count <urn:not:a:literal> ;
                        edge:note "anything", <urn:anything> .
                    """);

            var errors = edges.validate(data, Values.iri("urn:e:1")).errors().stream()
                    .map(error -> error.path() + "=" + error.kind())
                    .toList();

            assertThat(errors).containsExactlyInAnyOrder(
                    "tags=CARDINALITY",
                    "status=NOT_AN_IRI",
                    "child=NOT_AN_IRI",
                    "member=NOT_AN_IRI",
                    "count=DATATYPE");
        }

        @Test
        void cyclicExtendsTerminatesWithBothShapesProperties() {
            var data = turtle("""
                    @prefix edge: <https://example.org/edge#> .
                    <urn:l:1> a edge:LoopA .
                    """);

            var paths = edges.validate(data, Values.iri("urn:l:1")).errors().stream().map(ValidationError::path).toList();

            assertThat(paths).containsExactlyInAnyOrder("a", "b");
        }
    }

    @Test
    void cyclicDataTerminates() {
        var cyclic = parseOntology("""
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex: <https://example.org/ontology#> .
                ex:NodeShape a hsd:Shape ; rdfs:label "Node" ; hsd:targetClass ex:Node ; hsd:property ex:NodeShape_next .
                ex:NodeShape_next a hsd:Property ; rdfs:label "next" ; hsd:path ex:next ;
                    hsd:nodeShape ex:NodeShape ; hsd:minCount 1 ; hsd:maxCount 1 .
                """);
        var data = turtle("""
                <urn:n:1> a ex:Node ; ex:next <urn:n:2> .
                <urn:n:2> a ex:Node ; ex:next <urn:n:1> .
                """);

        assertThat(ShapeValidator.of(cyclic).validate(data, Values.iri("urn:n:1")).isValid()).isTrue();
    }

    private static ValidationError onlyError(ValidationResult result) {
        assertThat(result.errors()).hasSize(1);
        return result.errors().getFirst();
    }

    private static Model turtle(String body) {
        try {
            return Rio.parse(new StringReader(PREFIXES + body), "", RDFFormat.TURTLE);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ParsedOntology ontology(String resource) {
        try (var in = ShapeValidatorTest.class.getResourceAsStream(resource)) {
            return new OntologyParser().parse(in, RDFFormat.TURTLE, "https://example.org/");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ParsedOntology parseOntology(String turtle) {
        try {
            return new OntologyParser().parse(new java.io.ByteArrayInputStream(turtle.getBytes()), RDFFormat.TURTLE, "https://example.org/");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
