package org.hypersona.sdk.rdf.generator;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.json.Json;
import jakarta.json.JsonStructure;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.validation.ShapeValidator;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A property marked {@code hsd:anyValue true} takes any RDF value, an IRI or a literal of any datatype: the Java
 * binding is typed RDF4J {@code Value}, the context maps its term without a coercion, the schema accepts any JSON and
 * the validator accepts every term. The marker wins over {@code hsd:datatype}.
 */
class AnyValueGenerationTest {

    private static final String ONTOLOGY = """
            @prefix hsd:  <https://hypersona.org/sdk/domain#> .
            @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
            @prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
            @prefix ex:   <https://example.org/ontology#> .

            ex:ConstraintShape a hsd:Shape ;
                rdfs:label "Constraint" ;
                hsd:targetClass ex:Constraint ;
                hsd:jsonLdContext <https://example.org/v1> ;
                hsd:property ex:ConstraintShape_rightOperand, ex:ConstraintShape_hints, ex:ConstraintShape_note .

            ex:ConstraintShape_rightOperand a hsd:Property ;
                rdfs:label "rightOperand" ;
                hsd:path ex:rightOperand ;
                hsd:anyValue true ;
                hsd:datatype xsd:dateTime ;
                hsd:minCount 1 ;
                hsd:maxCount 1 .

            ex:ConstraintShape_hints a hsd:Property ;
                rdfs:label "hints" ;
                hsd:path ex:hint ;
                hsd:anyValue true ;
                hsd:minCount 0 ;
                hsd:maxCount -1 .

            ex:ConstraintShape_note a hsd:Property ;
                rdfs:label "note" ;
                hsd:path ex:note ;
                hsd:anyValue true ;
                hsd:minCount 0 ;
                hsd:maxCount 1 .
            """;

    @Test
    void anAnyValuePropertyIsOpenInEveryArtefact(@TempDir Path dir) throws IOException {
        var source = Files.createDirectories(dir.resolve("ontology"));
        Files.writeString(source.resolve("constraint.ttl"), ONTOLOGY);
        var java = dir.resolve("java");
        var contexts = dir.resolve("contexts");
        var schemas = dir.resolve("schemas");

        new RdfGenerator(RdfGeneratorOptions.builder("com.example.rules")
                .generateJsonLdContexts(true)
                .generateSetters(true)
                .generateJsonSchema(true)
                .build()).generate(source, java, contexts, schemas);

        var context = Files.readString(contexts.resolve("Constraint.context.jsonld")).replaceAll("\\s", "");
        assertThat(context)
                .contains("\"rightOperand\":\"https://example.org/ontology#rightOperand\"")
                .contains("\"note\":\"https://example.org/ontology#note\"")
                .contains("\"hints\":{\"@id\":\"https://example.org/ontology#hint\",\"@container\":\"@set\"}")
                .doesNotContain("xsd");

        var schema = Files.readString(schemas.resolve("Constraint.schema.json")).replaceAll("\\s", "");
        assertThat(schema)
                .contains("\"rightOperand\":{}")
                .contains("\"note\":{}")
                .contains("\"hints\":{\"type\":\"array\",\"items\":{}}");

        var binding = Files.readString(java.resolve("com/example/rules/Constraint.java"));
        assertThat(binding)
                .contains("import org.eclipse.rdf4j.model.Value;")
                .contains("Value rightOperand()")
                .contains("void setRightOperand(Value rightOperand)")
                .contains("Optional<Value> note()")
                .contains("void setNote(Value note)")
                .contains("List<Value> hints()")
                .contains("void setHints(List<Value> hints)")
                .doesNotContain("datatype =");
    }

    @Test
    void eachKindOfValueKeepsItsJsonFormThroughTheGeneratedContext() throws IOException {
        var ontology = new OntologyParser().parse(
                new ByteArrayInputStream(ONTOLOGY.getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE,
                "https://example.org/");
        var context = (JsonStructure) new JsonLdContextGenerator().contexts(ontology)
                .get(Values.iri("https://example.org/ontology#ConstraintShape")).get("@context");
        var operand = Values.iri("https://example.org/ontology#rightOperand");

        for (var form : List.of(
                "\"todo\"",
                "{\"@id\":\"https://example.org/shapes#Todo\"}",
                "{\"@type\":\"http://www.w3.org/2001/XMLSchema#dateTime\",\"@value\":\"2027-01-01T00:00:00Z\"}")) {
            var document = Json.createObjectBuilder()
                    .add("@context", context)
                    .add("@id", "urn:c:1")
                    .add("@type", "Constraint")
                    .add("rightOperand", Json.createReader(new StringReader(form)).readValue())
                    .build();

            var model = new JsonLdToRdfConverter(null).toRdf4jModel(document.toString());
            var framed = new RdfToJsonLdConverter(null, true)
                    .convert(RdfUtils.fromModel(model), "urn:c:1",
                            RdfToJsonLdConverter.JsonStructureContext.of(context, List.of("https://example.org/v1")))
                    .asJsonObject();

            assertThat(model.filter(null, operand, null)).as(form).hasSize(1);
            assertThat(framed).as(form)
                    .containsEntry("rightOperand", Json.createReader(new StringReader(form)).readValue());
        }
    }

    @Test
    void theValidatorAcceptsAStringAnIriAndATypedLiteral() throws IOException {
        var ontology = new OntologyParser().parse(
                new ByteArrayInputStream(ONTOLOGY.getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE,
                "https://example.org/");
        var validator = ShapeValidator.of(ontology);

        for (var operand : new String[] {
            "\"todo\"", "<https://example.org/shapes#Todo>", "\"2027-01-01T00:00:00Z\"^^xsd:dateTime", "42"
        }) {
            var data = Rio.parse(new StringReader("""
                    @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                    @prefix ex:  <https://example.org/ontology#> .
                    <urn:c:1> a ex:Constraint ; ex:rightOperand %s ; ex:hint "a", <urn:hint:b>, 3 .
                    """.formatted(operand)), "", RDFFormat.TURTLE);

            assertThat(validator.validate(data, Values.iri("urn:c:1")).errors()).as(operand).isEmpty();
        }
    }

    @Test
    void theValidatorStillCountsTheValues() throws IOException {
        var ontology = new OntologyParser().parse(
                new ByteArrayInputStream(ONTOLOGY.getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE,
                "https://example.org/");
        var data = Rio.parse(new StringReader("""
                @prefix ex: <https://example.org/ontology#> .
                <urn:c:1> a ex:Constraint ; ex:note "a", <urn:b> .
                """), "", RDFFormat.TURTLE);

        var result = ShapeValidator.of(ontology).validate(data, Values.iri("urn:c:1"));

        assertThat(result.errors()).extracting(error -> error.kind().name())
                .containsExactlyInAnyOrder("MISSING", "CARDINALITY");
    }
}
