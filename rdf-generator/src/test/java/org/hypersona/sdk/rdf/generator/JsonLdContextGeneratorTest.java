package org.hypersona.sdk.rdf.generator;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class JsonLdContextGeneratorTest {

    private JsonLdContextGenerator generator;
    private ParsedOntology ontology;

    @BeforeEach
    void setUp() throws IOException {
        generator = new JsonLdContextGenerator();
        ontology = parse("/sample-ontology.ttl");
    }

    @Test
    void generatesContextForEachShape(@TempDir Path tempDir) throws IOException {
        var files = generator.generate(ontology, tempDir);
        assertThat(files).hasSize(2);
        assertThat(tempDir.resolve("Person.context.jsonld")).exists();
        assertThat(tempDir.resolve("Address.context.jsonld")).exists();
    }

    @Test
    void contextIsTypeScopedUnderShapeShortName() {
        var context = context(ontology, "Person");

        assertThat(context).containsKey("Person");
        var personScope = context.getJsonObject("Person");
        assertThat(personScope.getString("@id")).isEqualTo("https://example.org/ontology#Person");
        assertThat(personScope).containsKey("@context");
    }

    @Test
    void typeScopedContextHoldsPropertyMappings() {
        var inner = scope(ontology, "Person");

        assertThat(inner.getString("name")).isEqualTo("https://example.org/ontology#name");
    }

    @Test
    void literalPropertyIsCoercedToADatatypeJsonCannotCarry() throws IOException {
        var inner = scope(parse("/extended-ontology.ttl"), "BaseEvent");

        assertThat(inner.getString("xsd")).isEqualTo("http://www.w3.org/2001/XMLSchema#");
        assertThat(inner.getJsonObject("startedAt")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#startedAt", "@type": "xsd:dateTime"}"""));
    }

    @Test
    void literalPropertyWithAJsonNativeDatatypeIsNotCoerced() throws IOException {
        assertThat(scope(ontology, "Person").getString("age")).isEqualTo("https://example.org/ontology#age");
        assertThat(scope(parse("/extended-ontology.ttl"), "BaseEvent").get("active").toString())
                .doesNotContain("xsd:boolean");
    }

    @Test
    void integerSubtypeThatFramesAsATypedLiteralIsCoerced() {
        assertThat(scope(ontology, "Person").getJsonObject("score")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#score", "@type": "xsd:nonNegativeInteger"}"""));
        assertThat(scope(ontology, "Person").getString("xsd")).isEqualTo("http://www.w3.org/2001/XMLSchema#");
    }

    @Test
    void contextWithoutCoercionsHasNoXsdPrefix() {
        assertThat(scope(ontology, "Address")).doesNotContainKey("xsd");
    }

    @Test
    void multiValuedPropertyKeepsAnArray() {
        assertThat(scope(ontology, "Person").getJsonObject("emails")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#email", "@container": "@set"}"""));
    }

    @Test
    void contextEmbedsTheTypeScopedTermsOfNestedShapes() {
        var context = context(ontology, "Person");

        assertThat(context).containsOnlyKeys("Person", "Address");
        assertThat(context.getJsonObject("Address").getString("@id")).isEqualTo("https://example.org/ontology#Address");
    }

    @Test
    void nestedShapePropertyUsesIdType() {
        assertThat(scope(ontology, "Person").getJsonObject("address")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#address", "@type": "@id"}"""));
    }

    @Test
    void uriPropertyUsesIdType() {
        assertThat(scope(ontology, "Person").getJsonObject("employer")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#employer", "@type": "@id"}"""));
    }

    @Test
    void enumerationPropertyMapsMemberShortNamesToMemberIris() {
        assertThat(scope(ontology, "Person").getJsonObject("status")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#status", "@type": "@vocab", "@context": {
                    "active": "https://example.org/ontology#Active",
                    "inactive": "https://example.org/ontology#Inactive",
                    "pending": "https://example.org/ontology#Pending"}}"""));
    }

    @Test
    void unresolvableEnumerationPropertyFallsBackToIdType() throws IOException {
        var unresolvable = parse("/unresolvable-enum-ontology.ttl");
        var shape = unresolvable.shapes().getFirst();
        var context = new JsonLdContextGenerator().contexts(unresolvable)
                .get(Values.iri(shape.getId().toString())).getJsonObject("@context");

        assertThat(context.toString()).doesNotContain("@vocab");
    }

    @Test
    void unionPropertyMappedAsIdType() throws IOException {
        var unionOntology = parse("/union-ontology.ttl");

        assertThat(scope(unionOntology, "Collection").getJsonObject("items")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#items", "@type": "@id", "@container": "@set"}"""));
    }

    @Test
    void childShapeInheritsParentMappings() throws IOException {
        var extended = parse("/extended-ontology.ttl");
        var parent = scope(extended, "BaseEvent");
        var child = scope(extended, "Meeting");

        assertThat(child.keySet()).containsAll(parent.keySet());
    }

    @Test
    void generatedFileContainsValidJson(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        var content = Files.readString(tempDir.resolve("Person.context.jsonld"));

        assertThat(content)
                .contains("\"@context\"")
                .contains("\"Person\"")
                .contains("\"@id\" : \"https://example.org/ontology#Person\"")
                .contains("\"name\" : \"https://example.org/ontology#name\"");
    }

    @Test
    void shapeWithoutTargetClassFallsBackToFlatPropertyContext() throws IOException {
        var context = context(parse("/coverage-ontology.ttl"), "Ghost");

        assertThat(context).doesNotContainKey("Ghost");
        assertThat(context.getJsonObject("choice")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#choice", "@type": "@id"}"""));
    }

    @Test
    void skipsPropertiesWithNullPathIri() throws IOException {
        var metadataScope = context(parse("/extended-ontology.ttl"), "Metadata").getJsonObject("Metadata");

        assertThat(metadataScope).doesNotContainKey("@context");
    }

    @Test
    void doesNotGenerateContextForSyntheticUnions(@TempDir Path tempDir) throws IOException {
        var unionOntology = parse("/union-ontology.ttl");
        generator.generate(unionOntology, tempDir);

        assertThat(tempDir.resolve("Collection.context.jsonld")).exists();
        assertThat(tempDir.resolve("Container.context.jsonld")).exists();
        assertThat(tempDir.resolve("DataResource.context.jsonld")).exists();
        assertThat(tempDir.resolve("CollectionItemsValue.context.jsonld")).doesNotExist();
        assertThat(tempDir.resolve("CollectionPrimaryValue.context.jsonld")).doesNotExist();
    }

    @Test
    void untypedNestedShapeTermsArePropertyScoped() throws IOException {
        var constraint = scope(parse("/untyped-nested-ontology.ttl"), "Policy").getJsonObject("constraint");

        assertThat(constraint.getString("@id")).isEqualTo("https://example.org/ontology#constraint");
        assertThat(constraint.getString("@container")).isEqualTo("@set");
        var terms = constraint.getJsonObject("@context");
        assertThat(terms.getString("operand")).isEqualTo("https://example.org/ontology#operand");
        assertThat(terms.getJsonObject("until")).isEqualTo(json("""
                {"@id": "https://example.org/ontology#until", "@type": "xsd:dateTime"}"""));
        assertThat(terms.getString("xsd")).isEqualTo("http://www.w3.org/2001/XMLSchema#");
    }

    @Test
    void anUntypedShapeWithoutPropertiesAddsNoScopedContext() throws IOException {
        var marker = scope(parse("/untyped-nested-ontology.ttl"), "Policy").getJsonObject("marker");

        assertThat(marker.getString("@id")).isEqualTo("https://example.org/ontology#marker");
        assertThat(marker).doesNotContainKey("@context");
    }

    @Test
    void anUntypedShapeThatNestsItselfStopsAtTheSecondLevel() throws IOException {
        var terms = scope(parse("/untyped-nested-ontology.ttl"), "Policy").getJsonObject("constraint")
                .getJsonObject("@context");

        var and = terms.getJsonObject("and");
        assertThat(and.getString("@id")).isEqualTo("https://example.org/ontology#and");
        assertThat(and).doesNotContainKey("@context");
    }

    @Test
    void aTypedShapeReachedThroughAnUntypedOneKeepsItsTypeScopedTerms() throws IOException {
        var context = context(parse("/untyped-nested-ontology.ttl"), "Policy");

        assertThat(context).containsKey("Party");
        assertThat(context.getJsonObject("Party").getJsonObject("@context").getString("name"))
                .isEqualTo("https://example.org/ontology#name");
    }

    @Test
    void anUntypedNestedNodeReadsBackWithItsTerms() throws Exception {
        var context = context(parse("/untyped-nested-ontology.ttl"), "Policy");
        var document = Json.createObjectBuilder()
                .add("@context", context)
                .add("@id", "https://example.org/p1")
                .add("@type", "Policy")
                .add("constraint", Json.createArrayBuilder().add(Json.createObjectBuilder()
                        .add("operand", "client")
                        .add("until", "2027-01-01T00:00:00Z")
                        .add("party", Json.createObjectBuilder().add("@type", "Party").add("name", "Ada"))))
                .build();

        var model = new org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter(null).toRdf4jModel(document.toString());

        assertThat(model.filter(null, Values.iri("https://example.org/ontology#operand"), Values.literal("client")))
                .hasSize(1);
        assertThat(model.filter(null, Values.iri("https://example.org/ontology#until"), null).objects())
                .allSatisfy(until -> assertThat(((org.eclipse.rdf4j.model.Literal) until).getDatatype().stringValue())
                        .isEqualTo("http://www.w3.org/2001/XMLSchema#dateTime"));
        assertThat(model.filter(null, Values.iri("https://example.org/ontology#name"), Values.literal("Ada")))
                .hasSize(1);
    }

    private JsonObject context(ParsedOntology parsed, String shapeName) {
        var shape = parsed.shapes().stream()
                .filter(s -> s.name().equals(shapeName))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Shape not found: " + shapeName));
        return generator.contexts(parsed).get(Values.iri(shape.getId().toString())).getJsonObject("@context");
    }

    private JsonObject scope(ParsedOntology parsed, String shapeName) {
        return context(parsed, shapeName).getJsonObject(shapeName).getJsonObject("@context");
    }

    private static JsonObject json(String value) {
        return Json.createReader(new java.io.StringReader(value)).readObject();
    }

    private static ParsedOntology parse(String resource) throws IOException {
        var parser = new OntologyParser();
        try (var in = JsonLdContextGeneratorTest.class.getResourceAsStream(resource)) {
            return parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }
}
