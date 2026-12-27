package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import com.apicatalog.jsonld.JsonLd;
import jakarta.json.Json;
import jakarta.json.JsonStructure;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.DocumentLoaderHelper;
import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Holds {@link RdfToJsonLdConverter} against Titanium JSON-LD 1.7.0, which wrote documents up to SDK 4.9.0. The text is
 * compared, not the JSON, so the order of the keys counts too.
 */
class RdfToJsonLdEquivalenceTest {

    private static final String VOCABULARY = """
            {"@vocab": "https://e/", "id": "@id", "type": "@type", "p0": {"@id": "https://e/p0", "@container": "@set"},
             "p1": {"@id": "https://e/p1", "@type": "@id"}, "p2": {"@id": "https://e/p2", "@container": "@language"}}
            """;

    private final RdfToJsonLdConverter converter = new RdfToJsonLdConverter(DocumentLoaderHelper.createTestInstance());

    static Stream<Long> seeds() {
        return IntStream.range(0, 1_000).mapToObj(Long::valueOf);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void writesWhatTitanium17Wrote(long seed) {
        var model = model(seed);
        var quads = quads(model);

        assertThat(converter.expanded(model)).hasToString(Titanium17Reference.fromRdf(quads, false));
        assumeFalse(quads.stream().anyMatch(RdfToJsonLdEquivalenceTest::isBeyondLong));
        assertThat(converter.withNativeTypes(true).expanded(model))
                .hasToString(Titanium17Reference.fromRdf(quads, true));
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void framesAsTitanium17Did(long seed) {
        var model = model(seed);
        var random = new Random(seed);
        var frame = switch (random.nextInt(4)) {
            case 0 -> "{\"@context\": %s, \"id\": \"https://e/s%d\"}".formatted(VOCABULARY, random.nextInt(5));
            case 1 -> "{\"@context\": %s, \"type\": \"T%d\"}".formatted(VOCABULARY, random.nextInt(4));
            case 2 -> "{\"@context\": %s, \"type\": \"T%d\", \"p1\": {\"@embed\": \"@never\"}, \"@explicit\": true}"
                    .formatted(VOCABULARY, random.nextInt(4));
            default -> "{\"@context\": %s}".formatted(VOCABULARY);
        };

        assertThat(framed(model, frame)).as(frame)
                .isEqualTo(Titanium17Reference.frame(Titanium17Reference.fromRdf(quads(model), false), frame));
    }

    /** The server writes a document back in the names of its own context with Titanium itself. */
    @ParameterizedTest
    @MethodSource("seeds")
    void compactsAsTitanium17Did(long seed) throws Exception {
        var expanded = Titanium17Reference.fromRdf(quads(model(seed)), false);
        var context = "{\"@context\": %s}".formatted(VOCABULARY);

        var compact = JsonLd.compact(JsonLdDocuments.of(json(expanded)), JsonLdDocuments.of(json(context)),
                JsonLdToRdfConverter.options(null).base("https://e/s1"));

        assertThat(JsonLdDocuments.toJson(JsonLdDocuments.withContextLast(compact)))
                .hasToString(Titanium17Reference.compact(expanded, context, "https://e/s1"));
    }

    /**
     * Titanium 1.7 ended in an error here. Titanium 2.0.1 loses the text, as docs/jsonld.md tells. When this fails after
     * an update of Titanium, take it off both.
     */
    @Test
    void losesATextOfALanguageMapWhereTheContextRenamesValue() throws Exception {
        var expanded = json("[{\"https://e/p\": [{\"@value\": \"text\", \"@language\": \"en\"}]}]");
        var context = json("""
                {"@context": {"value": "@value", "p": {"@id": "https://e/p", "@container": "@language"}}}""");

        var compact = JsonLd.compact(JsonLdDocuments.of(expanded), JsonLdDocuments.of(context),
                JsonLdToRdfConverter.options(null));

        assertThat(JsonLdDocuments.toJson(compact.get("p"))).hasToString("{\"en\":null}");
        assertThatThrownBy(() -> Titanium17Reference.compact(expanded.toString(), context.toString(), "https://e/"))
                .isInstanceOf(RuntimeException.class);
    }

    static Stream<Arguments> frames() {
        return Stream.of(
                Arguments.of("one match is the document itself", "{\"@context\": {\"@vocab\": \"urn:ex:\"}, \"@type\": \"Place\"}"),
                Arguments.of("several matches go in @graph", "{\"@context\": {\"@vocab\": \"urn:ex:\"}, \"@type\": \"Person\"}"),
                Arguments.of("no match is an empty document", "{\"@context\": {\"@vocab\": \"urn:ex:\"}, \"@type\": \"Nothing\"}"),
                Arguments.of("a frame that names @graph", "{\"@context\": {\"@vocab\": \"urn:ex:\"}, \"@graph\": {\"@type\": \"Place\"}}"),
                Arguments.of("omitGraph false, one match", "{\"@context\": {\"@vocab\": \"urn:ex:\"}, \"@type\": \"Place\", \"@omitGraph\": false}"),
                Arguments.of("a default for what is not there",
                        "{\"@context\": {\"@vocab\": \"urn:ex:\"}, \"@type\": \"Place\", \"mayor\": {\"@default\": \"nobody\"}}"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("frames")
    void shapesTheResultAsTitanium17Did(String name, String frame) {
        var model = new JsonLdToRdfConverter(null).toRdf4jModel("""
                {
                  "@context": {"@vocab": "urn:ex:"},
                  "@graph": [
                    {"@id": "urn:a", "@type": "Person", "name": "Ann", "knows": {"@id": "urn:b"}},
                    {"@id": "urn:b", "@type": "Person", "name": "Bob"},
                    {"@id": "urn:c", "@type": "Place", "name": "Ghent"}
                  ]
                }
                """);

        assertThat(framed(model, frame))
                .isEqualTo(Titanium17Reference.frame(Titanium17Reference.fromRdf(quads(model), false), frame));
    }

    @Test
    void framesACredentialAsTitanium17Did() throws Exception {
        var model = JsonLdHelper.getJsonLdToRdfConverter().toRdf4jModel(resource("/data/vc-expanded.jsonld"));
        var frame = resource("/data/vc-frame.jsonld");

        var framed = framed(model, frame);

        assertThat(framed).isEqualTo(Titanium17Reference.frame(Titanium17Reference.fromRdf(quads(model), false), frame));
        assertThat(json(framed)).isEqualTo(json(resource("/data/vc-framed-expected.jsonld")));
    }

    static Stream<Arguments> lists() {
        return Stream.of(
                Arguments.of("a list", "<urn:a> <urn:p> (1 \"two\" <urn:three>) ."),
                Arguments.of("an empty list", "<urn:a> <urn:p> () ."),
                Arguments.of("a list in a list", "<urn:a> <urn:p> (() (1 (2)) 3) ."),
                Arguments.of("two lists of one property", "<urn:a> <urn:p> (1), (2) ."),
                Arguments.of("a list two things name", "<urn:a> <urn:p> _:l . <urn:b> <urn:p> _:l . _:l rdf:first 1 ; rdf:rest () ."),
                Arguments.of("a list nothing names", "[] rdf:first 1 ; rdf:rest (2) ."),
                Arguments.of("a place with a name", "<urn:a> <urn:p> <urn:l> . <urn:l> rdf:first 1 ; rdf:rest (2) ."),
                Arguments.of("a place typed as a list", "<urn:a> <urn:p> [ a rdf:List ; rdf:first 1 ; rdf:rest (2) ] ."),
                Arguments.of("a place typed as something else", "<urn:a> <urn:p> [ a <urn:T> ; rdf:first 1 ; rdf:rest (2) ] ."),
                Arguments.of("a place with two values", "<urn:a> <urn:p> [ rdf:first 1, 2 ; rdf:rest (3) ] ."),
                Arguments.of("a place that says more", "<urn:a> <urn:p> [ rdf:first 1 ; rdf:rest (2) ; <urn:q> 3 ] ."),
                Arguments.of("a place without a value", "<urn:a> <urn:p> [ rdf:rest (2) ] ."),
                Arguments.of("a ring", "_:a rdf:first 1 ; rdf:rest _:b . _:b rdf:first 2 ; rdf:rest _:a ."),
                Arguments.of("a list that holds itself", "_:a rdf:first _:a ; rdf:rest () . <urn:a> <urn:p> 1 ."),
                Arguments.of("two lists that hold each other", "_:a rdf:first _:b ; rdf:rest () . _:b rdf:first _:a ; rdf:rest () ."),
                Arguments.of("a list in a graph", "<urn:g> { <urn:a> <urn:p> (1 2) }"),
                Arguments.of("a list named from another graph", "_:l rdf:first 1 ; rdf:rest () . <urn:g> { <urn:a> <urn:p> _:l }"),
                Arguments.of("a graph that says nothing more", "<urn:g> { <urn:a> <urn:p> <urn:b> } <urn:b> <urn:p> <urn:g> ."));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lists")
    void writesListsAsTitanium17Did(String name, String trig) throws Exception {
        var prefix = "@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> . ";
        var model = Rio.parse(new StringReader(prefix + trig), RDFFormat.TRIG);

        assertThat(converter.expanded(model)).hasToString(Titanium17Reference.fromRdf(quads(model), false));
    }

    private static Model model(long seed) {
        return new JsonLdToRdfConverter(null).toRdf4jModel(new RandomDocument(new Random(seed)).valid().toString());
    }

    /** The default graph first, then each named graph, as the converter reads a model. */
    private static List<List<String>> quads(Model model) {
        var statements = new ArrayList<Statement>(model.filter(null, null, null, (Resource) null));
        model.contexts().stream().filter(Objects::nonNull)
                .forEach(graph -> statements.addAll(model.filter(null, null, null, graph)));
        return statements.stream().map(Titanium17Reference::quad).toList();
    }

    private static boolean isBeyondLong(List<String> quad) {
        return "http://www.w3.org/2001/XMLSchema#integer".equals(quad.get(3))
                && new BigInteger(quad.get(2)).bitLength() > 63;
    }

    private String framed(Model model, String frame) {
        try {
            return converter.convert(model, json(frame)).toString();
        } catch (JsonLdException e) {
            return ((com.apicatalog.jsonld.JsonLdException) e.getCause()).code().name();
        }
    }

    private static JsonStructure json(String text) {
        try (var reader = Json.createReader(new StringReader(text))) {
            return reader.read();
        }
    }

    private static String resource(String path) throws IOException {
        try (var in = RdfToJsonLdEquivalenceTest.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
