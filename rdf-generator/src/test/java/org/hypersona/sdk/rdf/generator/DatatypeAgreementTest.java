package org.hypersona.sdk.rdf.generator;

import com.github.erosb.jsonsKema.FormatValidationPolicy;
import com.github.erosb.jsonsKema.JsonParser;
import com.github.erosb.jsonsKema.SchemaLoader;
import com.github.erosb.jsonsKema.ValidationFailure;
import com.github.erosb.jsonsKema.Validator;
import com.github.erosb.jsonsKema.ValidatorConfig;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonStructure;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.JsonSchemaGenerator.Bundling;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.validation.ShapeValidator;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * For every literal datatype, the generated context, the generated schema and {@link ShapeValidator}
 * agree in both directions: JSON the schema accepts parses to a literal the validator accepts, and a
 * stored literal frames, with native types on, to JSON the schema accepts under the property's short key.
 */
class DatatypeAgreementTest {

    private static final String EX = "https://example.org/datatypes#";
    private static final IRI SHAPE = Values.iri(EX + "RecordShape");
    private static final String FOCUS = "urn:record:1";

    record Sample(IRI datatype, List<String> json, String stored) {
        @Override
        public String toString() {
            return datatype.getLocalName();
        }
    }

    static final List<Sample> SAMPLES = List.of(
            new Sample(XSD.STRING, List.of("\"Ada\""), "\"Ada\""),
            new Sample(RDF.LANGSTRING, List.of("{\"@value\": \"Bonjour\", \"@language\": \"fr\"}"), "\"Bonjour\"@fr"),
            new Sample(XSD.BOOLEAN, List.of("true", "false"), "\"true\"^^xsd:boolean"),
            new Sample(XSD.INTEGER, List.of("42", "-7", "5.0"), "\"42\"^^xsd:integer"),
            new Sample(XSD.LONG, List.of("9000000000"), "\"9000000000\"^^xsd:long"),
            new Sample(XSD.INT, List.of("7"), "\"7\"^^xsd:int"),
            new Sample(XSD.DOUBLE, List.of("1.5", "5"), "\"1.5\"^^xsd:double"),
            new Sample(XSD.FLOAT, List.of("1.5", "5"), "\"1.5\"^^xsd:float"),
            new Sample(XSD.DECIMAL, List.of("\"12.50\""), "\"12.50\"^^xsd:decimal"),
            new Sample(XSD.NON_NEGATIVE_INTEGER, List.of("8", "\"8\""), "\"8\"^^xsd:nonNegativeInteger"),
            new Sample(XSD.POSITIVE_INTEGER, List.of("8", "\"8\""), "\"8\"^^xsd:positiveInteger"),
            new Sample(XSD.NON_POSITIVE_INTEGER, List.of("-8", "0", "\"-8\""), "\"-8\"^^xsd:nonPositiveInteger"),
            new Sample(XSD.NEGATIVE_INTEGER, List.of("-8", "\"-8\""), "\"-8\"^^xsd:negativeInteger"),
            new Sample(XSD.UNSIGNED_LONG, List.of("18446744073709551615", "\"7\""), "\"18446744073709551615\"^^xsd:unsignedLong"),
            new Sample(XSD.UNSIGNED_INT, List.of("4294967295", "\"7\""), "\"7\"^^xsd:unsignedInt"),
            new Sample(XSD.UNSIGNED_SHORT, List.of("65535", "\"7\""), "\"7\"^^xsd:unsignedShort"),
            new Sample(XSD.UNSIGNED_BYTE, List.of("255", "\"7\""), "\"7\"^^xsd:unsignedByte"),
            new Sample(XSD.SHORT, List.of("-32768", "\"7\""), "\"7\"^^xsd:short"),
            new Sample(XSD.BYTE, List.of("127", "\"-7\""), "\"-7\"^^xsd:byte"),
            new Sample(XSD.DATETIME, List.of("\"2026-11-05T10:00:00Z\""), "\"2026-11-05T10:00:00Z\"^^xsd:dateTime"),
            new Sample(XSD.DATE, List.of("\"2026-11-03\""), "\"2026-11-03\"^^xsd:date"),
            new Sample(XSD.ANYURI, List.of("\"https://example.org/x\""), "\"https://example.org/x\"^^xsd:anyURI"),
            new Sample(XSD.GYEAR, List.of("\"2026\""), "\"2026\"^^xsd:gYear"));

    static Stream<Arguments> samples() {
        return SAMPLES.stream().flatMap(sample -> Stream.of(
                Arguments.of(sample, "one"),
                Arguments.of(sample, "many")));
    }

    @Test
    void everyRowOfTheDatatypeTableHasASample() {
        assertThat(SAMPLES).extracting(Sample::datatype)
                .containsAll(LiteralDatatype.table().stream().map(LiteralDatatype::iri).toList());
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("samples")
    void jsonTheSchemaAcceptsParsesToALiteralTheValidatorAccepts(Sample sample, String key) throws IOException {
        var artefacts = Artefacts.of(sample.datatype());
        for (var value : sample.json()) {
            var document = """
                    {"@id": "%s", "@type": "Record", "%s": %s}""".formatted(FOCUS, key, key.equals("many") ? "[" + value + "]" : value);

            artefacts.assertSchemasAccept(document);
            var model = artefacts.parse(document);
            var result = artefacts.validator().validate(model, Values.iri(FOCUS));
            assertThat(result.errors()).as("%s parsed to %s", value, model).isEmpty();
        }
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("samples")
    void storedLiteralFramesToJsonTheSchemaAcceptsUnderTheShortKey(Sample sample, String key) throws IOException {
        var artefacts = Artefacts.of(sample.datatype());
        var model = Rio.parse(new StringReader("""
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                <%s> a <%sRecord> ; <%s%s> %s ."""
                .formatted(FOCUS, EX, EX, key, sample.stored())), RDFFormat.TURTLE);
        assertThat(artefacts.validator().validate(model, Values.iri(FOCUS)).errors()).isEmpty();

        var framed = artefacts.frame(model);

        assertThat(framed).containsKey(key);
        artefacts.assertSchemasAccept(Json.createObjectBuilder(framed).remove("@context").build().toString());
    }

    private record Artefacts(JsonObject context, Map<Bundling, JsonObject> schemas, ShapeValidator validator) {

        static Artefacts of(IRI datatype) throws IOException {
            var ontology = ontology(datatype);
            return new Artefacts(
                    new JsonLdContextGenerator().contexts(ontology).get(SHAPE),
                    Map.of(Bundling.SELF_CONTAINED, new JsonSchemaGenerator().schemas(ontology, Bundling.SELF_CONTAINED).get(SHAPE),
                            Bundling.FILE_REFS, new JsonSchemaGenerator().schemas(ontology, Bundling.FILE_REFS).get(SHAPE)),
                    ShapeValidator.of(ontology));
        }

        void assertSchemasAccept(String document) {
            schemas.forEach((bundling, schema) -> {
                var loaded = new SchemaLoader(schema.toString(), URI.create("https://client.example/schemas/Record.schema.json")).load();
                ValidationFailure failure = Validator.create(loaded, new ValidatorConfig(FormatValidationPolicy.ALWAYS))
                        .validate(new JsonParser(document).parse());
                assertThat(failure).as("%s schema %s on %s", bundling, schema.getJsonObject("properties"), document).isNull();
            });
        }

        Model parse(String document) {
            var json = Json.createObjectBuilder(Json.createReader(new StringReader(document)).readObject())
                    .add("@context", context.get("@context"))
                    .build();
            return new JsonLdToRdfConverter(null).toRdf4jModel(json.toString());
        }

        JsonObject frame(Model model) {
            var frameContext = RdfToJsonLdConverter.JsonStructureContext.of((JsonStructure) context.get("@context"));
            return new RdfToJsonLdConverter(null, true).convert(RdfUtils.fromModel(model), FOCUS, frameContext).asJsonObject();
        }

        private static ParsedOntology ontology(IRI datatype) throws IOException {
            var turtle = """
                    @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                    @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                    @prefix ex:   <%s> .
                    ex:RecordShape a hsd:Shape ; rdfs:label "Record" ; hsd:targetClass ex:Record ;
                        hsd:property ex:RecordShape_one, ex:RecordShape_many .
                    ex:RecordShape_one a hsd:Property ; rdfs:label "one" ; hsd:path ex:one ;
                        hsd:datatype <%s> ; hsd:maxCount 1 .
                    ex:RecordShape_many a hsd:Property ; rdfs:label "many" ; hsd:path ex:many ;
                        hsd:datatype <%s> .
                    """.formatted(EX, datatype, datatype);
            return new OntologyParser().parse(new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8)),
                    RDFFormat.TURTLE, EX);
        }
    }
}
