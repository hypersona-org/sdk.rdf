package org.hypersona.sdk.rdf.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.validation.ShapeValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * THU-552: a link property can name the class of what it points to with {@code hsd:class}, like SHACL's
 * {@code sh:class}. The parse model reads it, the JSON Schema and the Java binding say it, the JSON-LD context and the
 * validator stay as they are (nothing checks the target's class on write), and a class on a property that is no link
 * is a warning.
 */
class LinkClassTest {

    private static final String ONTOLOGY = """
            @prefix hsd:    <https://hypersona.org/sdk/domain#> .
            @prefix rdfs:   <http://www.w3.org/2000/01/rdf-schema#> .
            @prefix xsd:    <http://www.w3.org/2001/XMLSchema#> .
            @prefix schema: <https://schema.org/> .
            @prefix ex:     <https://example.org/ontology#> .

            ex:PageShape a hsd:Shape ;
                rdfs:label "Page" ;
                hsd:targetClass ex:Page ;
                hsd:jsonLdContext <https://example.org/v1> ;
                hsd:property ex:Page-mentions, ex:Page-author, ex:Page-home, ex:Page-title .

            ex:Page-mentions a hsd:Property ;
                rdfs:label "mentions" ;
                hsd:path schema:mentions ;
                hsd:uri true ;
                hsd:class schema:Person, schema:Action ;
                hsd:minCount 0 ;
                hsd:maxCount -1 .

            ex:Page-author a hsd:Property ;
                rdfs:label "author" ;
                hsd:path schema:author ;
                hsd:uri true ;
                hsd:class schema:Person ;
                hsd:maxCount 1 .

            ex:Page-home a hsd:Property ;
                rdfs:label "home" ;
                hsd:path ex:home ;
                hsd:uri true ;
                hsd:maxCount 1 .

            ex:Page-title a hsd:Property ;
                rdfs:label "title" ;
                hsd:path schema:name ;
                hsd:datatype xsd:string ;
                hsd:class schema:Person ;
                hsd:maxCount 1 .
            """;

    @Test
    void theParseModelReadsTheClassesOfALink() throws IOException {
        var ontology = parse();
        var page = ontology.shapes().getFirst();

        assertThat(page.properties()).filteredOn(prop -> prop.name().equals("mentions")).singleElement()
                .satisfies(prop -> assertThat(prop.linkClasses())
                        .containsExactlyInAnyOrder("https://schema.org/Person", "https://schema.org/Action"));
        assertThat(page.properties()).filteredOn(prop -> prop.name().equals("home")).singleElement()
                .satisfies(prop -> assertThat(prop.linkClasses()).isEmpty());
    }

    @Test
    void theSchemaAndTheBindingSayWhatALinkPointsTo(@TempDir Path dir) throws IOException {
        var source = Files.createDirectories(dir.resolve("ontology"));
        Files.writeString(source.resolve("page.ttl"), ONTOLOGY);
        var java = dir.resolve("java");
        var contexts = dir.resolve("contexts");
        var schemas = dir.resolve("schemas");

        new RdfGenerator(RdfGeneratorOptions.builder("com.example.pages")
                .generateJsonLdContexts(true)
                .generateJsonSchema(true)
                .build()).generate(source, java, contexts, schemas);

        var schema = Files.readString(schemas.resolve("Page.schema.json")).replaceAll("\\s+", " ").replace(" : ", ": ");
        assertThat(schema)
                .contains("\"mentions\": { \"description\": \"A link to a resource of class https://schema.org/Action"
                        + " or https://schema.org/Person.\", \"type\": \"array\", \"items\": { \"type\": \"string\","
                        + " \"format\": \"uri\" } }")
                .contains("\"author\": { \"description\": \"A link to a resource of class https://schema.org/Person.\","
                        + " \"type\": \"string\", \"format\": \"uri\" }")
                .contains("\"home\": { \"type\": \"string\", \"format\": \"uri\" }")
                .contains("\"title\": { \"type\": \"string\" }");

        var binding = Files.readString(java.resolve("com/example/pages/Page.java"));
        assertThat(binding)
                .contains("A link to a resource of class https://schema.org/Person.")
                .contains("A link to a resource of class https://schema.org/Action or https://schema.org/Person.")
                .contains("List<URI> mentions()")
                .contains("Optional<URI> author()");

        var context = Files.readString(contexts.resolve("Page.context.jsonld")).replaceAll("\\s", "");
        assertThat(context)
                .contains("\"author\":{\"@id\":\"https://schema.org/author\",\"@type\":\"@id\"}")
                .doesNotContain("Person");
    }

    @Test
    void theValidatorTakesAnyIriForALinkWithAClass() throws IOException {
        var data = Rio.parse(new StringReader("""
                @prefix schema: <https://schema.org/> .
                @prefix ex:     <https://example.org/ontology#> .
                <urn:page:1> a ex:Page ; schema:author <urn:not-typed> ; schema:mentions <urn:a>, <urn:b> .
                """), "", RDFFormat.TURTLE);

        var result = ShapeValidator.of(parse()).validate(data, Values.iri("urn:page:1"));

        assertThat(result.errors()).isEmpty();
    }

    @Test
    void aClassOnAPropertyThatIsNoLinkIsAWarning() throws IOException {
        assertThat(parse().diagnostics())
                .singleElement()
                .satisfies(diagnostic -> {
                    assertThat(diagnostic.severity()).isEqualTo(OntologyDiagnostic.Severity.WARNING);
                    assertThat(diagnostic.code()).isEqualTo("LINK_CLASS_WITHOUT_URI");
                    assertThat(diagnostic.subjectIri()).isEqualTo("https://example.org/ontology#Page-title");
                    assertThat(diagnostic.targetIri()).isEqualTo("https://schema.org/Person");
                });
    }

    @Test
    void aClassOnAnAnyValueOrBlankNodePropertyIsAWarningAndNoDescription() throws IOException {
        var ontology = new OntologyParser().parse(new ByteArrayInputStream("""
                @prefix hsd:    <https://hypersona.org/sdk/domain#> .
                @prefix rdfs:   <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix xsd:    <http://www.w3.org/2001/XMLSchema#> .
                @prefix schema: <https://schema.org/> .
                @prefix ex:     <https://example.org/ontology#> .

                ex:RuleShape a hsd:Shape ;
                    rdfs:label "Rule" ;
                    hsd:targetClass ex:Rule ;
                    hsd:property ex:Rule-operand, [
                        a hsd:Property ;
                        rdfs:label "note" ;
                        hsd:path ex:note ;
                        hsd:datatype xsd:string ;
                        hsd:class schema:Person
                    ] .

                ex:Rule-operand a hsd:Property ;
                    rdfs:label "operand" ;
                    hsd:path ex:operand ;
                    hsd:uri true ;
                    hsd:anyValue true ;
                    hsd:class schema:Person .
                """.getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE, "https://example.org/");

        assertThat(ontology.diagnostics())
                .extracting(OntologyDiagnostic::code, OntologyDiagnostic::subjectIri)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("LINK_CLASS_WITHOUT_URI",
                                "https://example.org/ontology#Rule-operand"),
                        org.assertj.core.groups.Tuple.tuple("LINK_CLASS_WITHOUT_URI", null));
        assertThat(ontology.shapes().getFirst().properties())
                .allSatisfy(prop -> assertThat(ShapeSchemaWriter.linksTo(prop)).isNull());
    }

    @Test
    void aClassIriThatHoldsTheEndOfACommentStaysInsideTheJavadoc(@TempDir Path dir) throws IOException {
        var source = Files.createDirectories(dir.resolve("ontology"));
        Files.writeString(source.resolve("odd.ttl"), """
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex:   <https://example.org/ontology#> .
                ex:OddShape a hsd:Shape ; rdfs:label "Odd" ; hsd:targetClass ex:Odd ; hsd:property ex:Odd-link .
                ex:Odd-link a hsd:Property ; rdfs:label "link" ; hsd:path ex:link ; hsd:uri true ;
                    hsd:class <https://example.org/a*/b> ; hsd:maxCount 1 .
                """);
        var java = dir.resolve("java");

        new RdfGenerator(RdfGeneratorOptions.builder("com.example.odd").build())
                .generate(source, java, dir.resolve("contexts"));

        var binding = Files.readString(java.resolve("com/example/odd/Odd.java"));
        assertThat(binding).contains("A link to a resource of class https://example.org/a*&#47;b.")
                .doesNotContain("a*/b");
    }

    private static org.hypersona.sdk.rdf.generator.ontology.ParsedOntology parse() throws IOException {
        return new OntologyParser().parse(
                new ByteArrayInputStream(ONTOLOGY.getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE,
                "https://example.org/");
    }
}
