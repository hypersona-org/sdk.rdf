package org.hypersona.sdk.rdf.generator;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonStructure;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentContextFramingTest {

    @Test
    void singleContextIsAStringAndNestedNodeStaysEmbedded() throws IOException {
        var ontology = parseResource("/sample-ontology.ttl");
        var framed = frame(ontology, "Person", "https://example.org/ontology#PersonShape", "urn:p:1", """
                {"@id": "urn:p:1", "@type": "Person", "name": "Ada",
                 "address": {"@id": "urn:a:1", "@type": "Address", "city": "Ghent"}}""");

        assertThat(framed.getString("@context")).isEqualTo("https://example.org/contexts/person.jsonld");
        assertThat(framed.getJsonObject("address").getString("city")).isEqualTo("Ghent");
    }

    @Test
    void twoContextsOnOneShapeAreAnArray() throws IOException {
        var ontology = parseResource("/extended-ontology.ttl");
        var framed = frame(ontology, "BaseEvent", "https://example.org/ontology#BaseEventShape", "urn:e:1", """
                {"@id": "urn:e:1", "@type": "BaseEvent", "title": "Standup", "active": true}""");

        assertThat(strings(framed.getJsonArray("@context"))).containsExactly(
                "https://example.org/contexts/event1.jsonld",
                "https://example.org/contexts/event2.jsonld");
        assertThat(framed.getString("title")).isEqualTo("Standup");
    }

    @Test
    void extendsChainFlattensToAnArrayAndNestedNodeStaysEmbedded() throws IOException {
        var ontology = parse("""
                @prefix hsd: <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                @prefix ex: <https://example.org/store#> .
                ex:CidShape a hsd:Shape ; rdfs:label "CidResource" ; hsd:targetClass ex:CidResource ;
                    hsd:jsonLdContext <https://www.w3.org/ns/cid/v1> ;
                    hsd:property ex:CidShape_name .
                ex:CidShape_name a hsd:Property ; rdfs:label "name" ; hsd:path ex:name ;
                    hsd:datatype xsd:string ; hsd:maxCount 1 .
                ex:EndpointShape a hsd:Shape ; rdfs:label "Endpoint" ; hsd:targetClass ex:Endpoint ;
                    hsd:property ex:EndpointShape_url .
                ex:EndpointShape_url a hsd:Property ; rdfs:label "url" ; hsd:path ex:url ;
                    hsd:datatype xsd:string ; hsd:maxCount 1 .
                ex:StorageShape a hsd:Shape ; rdfs:label "Storage" ; hsd:targetClass ex:Storage ;
                    hsd:extends ex:CidShape ;
                    hsd:jsonLdContext <https://www.w3.org/ns/lws/v1> ;
                    hsd:property ex:StorageShape_service .
                ex:StorageShape_service a hsd:Property ; rdfs:label "service" ; hsd:path ex:service ;
                    hsd:nodeShape ex:EndpointShape ; hsd:maxCount 1 .
                """);
        var framed = frame(ontology, "Storage", "https://example.org/store#StorageShape", "urn:s:1", """
                {"@id": "urn:s:1", "@type": "Storage", "name": "main",
                 "service": {"@id": "urn:s:1/root", "@type": "Endpoint", "url": "https://h/root"}}""");

        assertThat(strings(framed.getJsonArray("@context"))).containsExactly(
                "https://www.w3.org/ns/cid/v1",
                "https://www.w3.org/ns/lws/v1");
        assertThat(framed.getJsonObject("service").getString("url")).isEqualTo("https://h/root");
    }

    private static JsonObject frame(ParsedOntology ontology, String shapeName, String shapeIri, String id, String body) {
        var shape = shape(ontology, shapeName);
        var iris = JsonLdContexts.flatten(shape, ontology.shapesByIri());
        var contextDocument = new JsonLdContextGenerator().contexts(ontology).get(Values.iri(shapeIri));
        var json = Json.createObjectBuilder(read(body))
                .add("@context", contextDocument.get("@context"))
                .build();
        var model = new JsonLdToRdfConverter(null).toRdf4jModel(json.toString());
        return new RdfToJsonLdConverter(null, true)
                .convert(RdfUtils.fromModel(model), id,
                        RdfToJsonLdConverter.JsonStructureContext.of((JsonStructure) contextDocument.get("@context"), iris))
                .asJsonObject();
    }

    private static List<String> strings(jakarta.json.JsonArray array) {
        return array.getValuesAs(jakarta.json.JsonString.class).stream()
                .map(jakarta.json.JsonString::getString)
                .toList();
    }

    private static ParsedOntology parseResource(String resource) throws IOException {
        try (var in = DocumentContextFramingTest.class.getResourceAsStream(resource)) {
            return new OntologyParser().parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    private static ParsedOntology parse(String turtle) throws IOException {
        return new OntologyParser().parse(
                new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8)),
                RDFFormat.TURTLE,
                "https://example.org/store");
    }

    private static HsdShape shape(ParsedOntology ontology, String name) {
        return ontology.shapes().stream()
                .filter(candidate -> candidate.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private static JsonObject read(String json) {
        return Json.createReader(new StringReader(json)).readObject();
    }
}
