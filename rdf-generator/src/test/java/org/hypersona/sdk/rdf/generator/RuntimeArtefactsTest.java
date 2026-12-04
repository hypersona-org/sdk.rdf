package org.hypersona.sdk.rdf.generator;

import com.github.erosb.jsonsKema.JsonParser;
import com.github.erosb.jsonsKema.SchemaLoader;
import com.github.erosb.jsonsKema.ValidationFailure;
import com.github.erosb.jsonsKema.Validator;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.util.Models;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.JsonSchemaGenerator.Bundling;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.validation.ShapeValidator;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RuntimeArtefactsTest {

    private static final String TODO = "https://shapehub.hypersona.org/todo/1.0.0#";
    private static final IRI TODO_SHAPE = Values.iri(TODO + "TodoShape");
    private static final IRI URGENT_TODO_SHAPE = Values.iri(TODO + "UrgentTodoShape");
    private static final IRI CHECKLIST_SHAPE = Values.iri(TODO + "ChecklistShape");
    private static final IRI STATUS_ENUM = Values.iri(TODO + "StatusEnum");
    private static final IRI END_TIME = Values.iri("https://schema.org/endTime");

    private static ParsedOntology ontology;
    private static Map<IRI, JsonObject> contexts;
    private static Map<IRI, JsonObject> bundled;

    @BeforeAll
    static void generate() throws IOException {
        try (var in = RuntimeArtefactsTest.class.getResourceAsStream("/todo-ontology.ttl")) {
            ontology = new OntologyParser().parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
        contexts = new JsonLdContextGenerator().contexts(ontology);
        bundled = new JsonSchemaGenerator().schemas(ontology, Bundling.SELF_CONTAINED);
    }

    @Test
    void contextsMatchGoldens() throws IOException {
        assertThat(contexts)
                .containsOnlyKeys(TODO_SHAPE, URGENT_TODO_SHAPE, CHECKLIST_SHAPE)
                .containsEntry(TODO_SHAPE, golden("Todo.context.jsonld"))
                .containsEntry(URGENT_TODO_SHAPE, golden("UrgentTodo.context.jsonld"))
                .containsEntry(CHECKLIST_SHAPE, golden("Checklist.context.jsonld"));
    }

    @Test
    void selfContainedSchemaMatchesGolden() throws IOException {
        assertThat(bundled)
                .containsOnlyKeys(TODO_SHAPE, URGENT_TODO_SHAPE, CHECKLIST_SHAPE, STATUS_ENUM)
                .containsEntry(TODO_SHAPE, golden("Todo.schema.json"));
    }

    @Test
    void selfContainedSchemasHaveOnlyLocalRefs() {
        for (var schema : bundled.values()) {
            assertThat(refs(schema)).allMatch(ref -> ref.startsWith("#/$defs/"));
        }
    }

    @Test
    void fileRefSchemasMatchTheFilesTheGeneratorWrites() throws IOException {
        var dir = java.nio.file.Files.createTempDirectory("schemas");
        new JsonSchemaGenerator().generate(ontology, dir);
        var inMemory = new JsonSchemaGenerator().schemas(ontology, Bundling.FILE_REFS);

        assertThat(inMemory)
                .containsEntry(TODO_SHAPE, read(java.nio.file.Files.readString(dir.resolve("Todo.schema.json"))))
                .containsEntry(STATUS_ENUM, read(java.nio.file.Files.readString(dir.resolve("Status.schema.json"))));
    }

    @Test
    void selfContainedSchemaAcceptsATodoWithMemberShortName() {
        var todo = """
                {"@type": "Todo", "name": "Pay rent", "status": "OPEN", "due": "2026-11-05T10:00:00Z",
                 "checklist": {"@type": "Checklist", "title": "Bills", "items": ["rent"]}}""";

        assertThat(validate(bundled.get(TODO_SHAPE), todo)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"@type\": \"Todo\", \"name\": \"Pay rent\", \"status\": \"MAYBE\"}",
            "{\"@type\": \"Todo\", \"status\": \"OPEN\"}",
            "{\"@type\": \"Todo\", \"name\": \"Pay rent\", \"checklist\": {\"@type\": \"Checklist\"}}"
    })
    void selfContainedSchemaRejectsAnInvalidTodo(String todo) {
        assertThat(validate(bundled.get(TODO_SHAPE), todo)).isNotNull();
    }

    @Test
    void contextCoercesDueToDateTime() {
        var model = parse(TODO_SHAPE, """
                {"@id": "urn:todo:1", "@type": "Todo", "name": "Pay rent", "due": "2026-11-05T10:00:00Z"}""");

        var due = Models.getPropertyLiteral(model, Values.iri("urn:todo:1"), END_TIME).orElseThrow();
        assertThat(due.getDatatype()).isEqualTo(XSD.DATETIME);
    }

    @Test
    void childContextCarriesInheritedProperties() {
        var model = parse(URGENT_TODO_SHAPE, """
                {"@id": "urn:todo:2", "@type": "UrgentTodo", "name": "Call", "reminder": "2026-11-04T09:00:00Z"}""");

        assertThat(Models.getPropertyString(model, Values.iri("urn:todo:2"), Values.iri("https://schema.org/name")))
                .contains("Call");
        assertThat(Models.getPropertyLiteral(model, Values.iri("urn:todo:2"), Values.iri(TODO + "reminderAt"))
                .map(Literal::getDatatype)).contains(XSD.DATETIME);
    }

    @Test
    void contextMapsMemberShortNameToMemberIri() {
        var model = parse(TODO_SHAPE, """
                {"@id": "urn:todo:3", "@type": "Todo", "name": "Pay rent", "status": "OPEN"}""");

        assertThat(Models.getPropertyIRI(model, Values.iri("urn:todo:3"), Values.iri("https://schema.org/actionStatus")))
                .contains(Values.iri(TODO + "status_open"));
    }

    @Test
    void contextStillAcceptsMemberIri() {
        var model = parse(TODO_SHAPE, """
                {"@id": "urn:todo:4", "@type": "Todo", "name": "Pay rent", "status": "%sstatus_done"}""".formatted(TODO));

        assertThat(Models.getPropertyIRI(model, Values.iri("urn:todo:4"), Values.iri("https://schema.org/actionStatus")))
                .contains(Values.iri(TODO + "status_done"));
    }

    @Test
    void selfContainedSchemaInlinesUnionsAndTheirMembers() throws IOException {
        var unions = parseFixture("/union-ontology.ttl");
        var schema = new JsonSchemaGenerator().schemas(unions, Bundling.SELF_CONTAINED)
                .get(Values.iri("https://example.org/ontology#CollectionShape"));

        assertThat(schema.getJsonObject("$defs").keySet())
                .containsExactlyInAnyOrder("CollectionItemsValue", "CollectionPrimaryValue", "Container", "DataResource");
        assertThat(validate(schema, """
                {"@type": "Collection", "items": [{"@type": "Container", "label": "inbox"}, {"@type": "DataResource", "size": 3}]}"""))
                .isNull();
        assertThat(validate(schema, """
                {"@type": "Collection", "items": [{"@type": "Container"}]}"""))
                .isNotNull();
    }

    @Test
    void selfReferenceBecomesARootRef() throws IOException {
        var edge = new JsonSchemaGenerator().schemas(parseFixture("/edge-ontology.ttl"), Bundling.SELF_CONTAINED)
                .get(Values.iri("https://example.org/edge#EdgeShape"));

        assertThat(refs(edge)).contains("#").doesNotContain("#/$defs/Edge");
    }

    @Test
    void nonXsdDatatypeIsCoercedWithItsFullIri() throws IOException {
        var context = new JsonLdContextGenerator().contexts(parseFixture("/edge-ontology.ttl"))
                .get(Values.iri("https://example.org/edge#EdgeShape"));

        assertThat(context.getJsonObject("@context").getJsonObject("Edge").getJsonObject("@context").getJsonObject("markup"))
                .isEqualTo(read("""
                        {"@id": "https://example.org/edge#markup", "@type": "http://www.w3.org/1999/02/22-rdf-syntax-ns#HTML"}"""));
    }

    @Test
    void cyclicExtendsTerminatesInSchemas() throws IOException {
        var schemas = new JsonSchemaGenerator().schemas(parseFixture("/edge-ontology.ttl"), Bundling.FILE_REFS);

        assertThat(schemas.get(Values.iri("https://example.org/edge#LoopAShape")).getJsonObject("properties"))
                .containsKeys("a", "b");
    }

    @Test
    void selfContainedSchemaHasNoRelativeId() {
        assertThat(bundled.values()).allSatisfy(schema -> assertThat(schema).doesNotContainKey("$id"));
    }

    @Test
    void cyclicExtendsTerminatesInContexts() throws IOException {
        var context = new JsonLdContextGenerator().contexts(parseFixture("/edge-ontology.ttl"))
                .get(Values.iri("https://example.org/edge#LoopAShape"));

        assertThat(context.getJsonObject("@context").getJsonObject("LoopA").getJsonObject("@context").keySet())
                .containsExactlyInAnyOrder("a", "b");
    }

    @Test
    void framedTodoKeepsShortKeysAndValidatesAgainstItsSchema() {
        var model = parse(TODO_SHAPE, """
                {"@id": "urn:todo:5", "@type": "Todo", "name": "Pay rent", "due": "2026-11-05T10:00:00Z", "status": "OPEN",
                 "checklist": {"@id": "urn:checklist:5", "@type": "Checklist", "title": "Bills", "items": ["rent"]}}""");

        var framed = frame(model, "urn:todo:5", contexts.get(TODO_SHAPE));

        assertThat(framed.getString("name")).isEqualTo("Pay rent");
        assertThat(framed.getString("due")).isEqualTo("2026-11-05T10:00:00Z");
        assertThat(framed.getString("status")).isEqualTo("OPEN");
        assertThat(framed.getJsonObject("checklist").getString("title")).isEqualTo("Bills");
        assertThat(framed.getJsonObject("checklist").getJsonArray("items")).containsExactly(Json.createValue("rent"));
        assertThat(validate(bundled.get(TODO_SHAPE), framed.toString())).isNull();
    }

    @Test
    void framedPersonKeepsNativeValuesUnderShortKeysAndValidatesAgainstItsSchema() throws IOException {
        var sample = parseFixture("/sample-ontology.ttl");
        var person = Values.iri("https://example.org/ontology#PersonShape");
        var context = new JsonLdContextGenerator().contexts(sample).get(person);
        var model = parse(context, """
                {"@id": "urn:p:1", "@type": "Person", "name": "Ada", "age": 42, "score": 7,
                 "emails": ["ada@example.org"], "status": "active",
                 "address": {"@id": "urn:a:1", "@type": "Address", "street": "Main St", "city": "Ghent"}}""");

        var framed = frame(model, "urn:p:1", context);

        assertThat(framed)
                .containsEntry("age", Json.createValue(42))
                .containsEntry("score", Json.createValue("7"));
        assertThat(framed.getJsonArray("emails")).containsExactly(Json.createValue("ada@example.org"));
        assertThat(framed.getString("status")).isEqualTo("active");
        assertThat(framed.getJsonObject("address").getString("city")).isEqualTo("Ghent");
        var schema = new JsonSchemaGenerator().schemas(sample, Bundling.SELF_CONTAINED).get(person);
        assertThat(validate(schema, framed.toString())).isNull();
    }

    @Test
    void memberlessEnumerationAcceptsNoValueInTheSchemaOrTheValidator() throws IOException {
        var turtle = """
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex:   <https://example.org/empty#> .
                ex:NothingEnum a hsd:Enumeration ; rdfs:label "Nothing" .
                ex:BoxShape a hsd:Shape ; rdfs:label "Box" ; hsd:targetClass ex:Box ; hsd:property ex:BoxShape_state .
                ex:BoxShape_state a hsd:Property ; rdfs:label "state" ; hsd:path ex:state ;
                    hsd:enumeration ex:NothingEnum ; hsd:maxCount 1 .
                """;
        var empty = new OntologyParser().parse(new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8)),
                RDFFormat.TURTLE, "https://example.org/empty");
        var box = Values.iri("https://example.org/empty#BoxShape");
        var document = """
                {"@id": "urn:box:1", "@type": "Box", "state": "https://example.org/empty#anything"}""";

        var model = parse(new JsonLdContextGenerator().contexts(empty).get(box), document);

        assertThat(validate(new JsonSchemaGenerator().schemas(empty, Bundling.SELF_CONTAINED).get(box), document)).isNotNull();
        assertThat(ShapeValidator.of(empty).validate(model, Values.iri("urn:box:1")).isValid())
                .isFalse();
    }

    private static JsonObject frame(Model model, String id, JsonObject contextDocument) {
        var context = RdfToJsonLdConverter.JsonStructureContext.of((jakarta.json.JsonStructure) contextDocument.get("@context"));
        return new RdfToJsonLdConverter(null, true).convert(RdfUtils.fromModel(model), id, context).asJsonObject();
    }

    private static ParsedOntology parseFixture(String resource) throws IOException {
        try (var in = RuntimeArtefactsTest.class.getResourceAsStream(resource)) {
            return new OntologyParser().parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    private static Model parse(IRI shape, String document) {
        return parse(contexts.get(shape), document);
    }

    private static Model parse(JsonObject contextDocument, String document) {
        var json = Json.createObjectBuilder(read(document))
                .add("@context", contextDocument.get("@context"))
                .build();
        return new JsonLdToRdfConverter(null).toRdf4jModel(json.toString());
    }

    private static ValidationFailure validate(JsonObject schema, String instance) {
        var loaded = new SchemaLoader(schema.toString(), URI.create("https://client.example/input-schema.json")).load();
        return Validator.forSchema(loaded).validate(new JsonParser(instance).parse());
    }

    private static List<String> refs(JsonValue value) {
        var found = new ArrayList<String>();
        switch (value) {
            case JsonObject object -> object.forEach((key, child) -> {
                if (key.equals("$ref")) {
                    found.add(((jakarta.json.JsonString) child).getString());
                } else {
                    found.addAll(refs(child));
                }
            });
            case JsonArray array -> array.forEach(child -> found.addAll(refs(child)));
            default -> {
                // Strings, numbers and literals hold no $ref.
            }
        }
        return found;
    }

    private static JsonObject golden(String name) throws IOException {
        try (var in = RuntimeArtefactsTest.class.getResourceAsStream("/expected/runtime/todo/" + name)) {
            return read(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private static JsonObject read(String json) {
        return Json.createReader(new StringReader(json)).readObject();
    }
}
