package org.hypersona.sdk.rdf.generator;

import com.github.erosb.jsonsKema.FormatValidationPolicy;
import com.github.erosb.jsonsKema.JsonParser;
import com.github.erosb.jsonsKema.Schema;
import com.github.erosb.jsonsKema.SchemaLoader;
import com.github.erosb.jsonsKema.Validator;
import com.github.erosb.jsonsKema.ValidatorConfig;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonStructure;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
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
import org.hypersona.sdk.rdf.validation.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class DatatypeAgreementTest {

    private static final String EX = "https://example.org/datatypes#";
    private static final String XSD_NS = XSD.NAMESPACE;
    private static final IRI SHAPE = Values.iri(EX + "RecordShape");
    private static final String FOCUS = "urn:record:1";
    private static final List<String> KEYS = List.of("one", "many");
    private static final ValueFactory LITERALS = SimpleValueFactory.getInstance();

    private static final List<IRI> DECLARED = Stream.concat(
            Stream.of("string", "boolean", "integer", "long", "int", "double", "float", "decimal",
                    "nonNegativeInteger", "positiveInteger", "nonPositiveInteger", "negativeInteger",
                    "unsignedLong", "unsignedInt", "unsignedShort", "unsignedByte", "short", "byte",
                    "dateTime", "date", "anyURI", "gYear", "time", "gYearMonth", "duration", "base64Binary",
                    "hexBinary", "gMonth", "gDay", "gMonthDay", "normalizedString", "token", "language",
                    "dateTimeStamp").map(name -> Values.iri(XSD_NS + name)),
            Stream.of(RDF.LANGSTRING, RDF.HTML, RDF.JSON, Values.iri(EX + "Custom"))).toList();

    private static final Map<IRI, List<String>> STORED = stored();

    private static final List<String> JSON_VALUES = List.of(
            "\"\"", "\"abc\"", "\"42\"", "\"-7\"", "\"+8\"", "\"-0\"", "\"1.5\"", "\"1.\"", "\"true\"",
            "42", "-7", "0", "1.5", "5.0", "8.0", "1e3", "9000000000", "2147483648", "3000000000",
            "18446744073709551615", "18446744073709551616", "123456789012345678901234567890",
            "9223372036854775807", "9223372036854775808", "-9223372036854775809", "100000000000000000000",
            "1e21", "-0.0", "1e400", "true", "false",
            "{\"@value\": \"x\", \"@language\": \"fr\"}",
            "\"2026-11-05T10:00:00Z\"", "\"2026-11-05T10:00:00\"", "\"2026-11-05T24:00:00Z\"",
            "\"2026-11-03\"", "\"https://example.org/x\"", "\"2026\"", "\"10:00:00\"", "\"P1D\"", "\"en\"");

    private static final Map<IRI, Artefacts> ARTEFACTS = new ConcurrentHashMap<>();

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
            new Sample(XSD.DATETIME, List.of("\"2026-11-05T10:00:00Z\"", "\"2026-11-05T10:00:00.5+01:00\""),
                    "\"2026-11-05T10:00:00Z\"^^xsd:dateTime"),
            new Sample(XSD.DATE, List.of("\"2026-11-03\""), "\"2026-11-03\"^^xsd:date"),
            new Sample(XSD.ANYURI, List.of("\"https://example.org/x\""), "\"https://example.org/x\"^^xsd:anyURI"),
            new Sample(XSD.GYEAR, List.of("\"2026\""), "\"2026\"^^xsd:gYear"),
            new Sample(RDF.JSON, List.of("{\"kty\": \"OKP\", \"x\": \"abc\"}", "[1, {\"a\": null}]", "\"text\"", "42",
                    "true"), "\"{\\\"kty\\\":\\\"OKP\\\"}\"^^<http://www.w3.org/1999/02/22-rdf-syntax-ns#JSON>"));

    static Stream<Arguments> samples() {
        return SAMPLES.stream().flatMap(sample -> KEYS.stream().map(key -> Arguments.of(sample, key)));
    }

    @Test
    void everyRowOfTheDatatypeTableHasASample() {
        assertThat(SAMPLES).extracting(Sample::datatype)
                .containsAll(LiteralDatatype.table().stream().map(LiteralDatatype::iri).toList());
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("samples")
    void jsonTheSchemaAcceptsParsesToALiteralTheValidatorAccepts(Sample sample, String key) {
        var artefacts = artefacts(sample.datatype());
        for (var value : sample.json()) {
            var document = document(key, key.equals("many") ? "[" + value + "]" : value);

            assertThat(artefacts.schemaFailures(document)).isEmpty();
            var model = artefacts.parse(document);
            var result = artefacts.validator().validate(model, Values.iri(FOCUS));
            assertThat(result.errors()).as("%s parsed to %s", value, model).isEmpty();
        }
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("samples")
    void storedLiteralFramesToJsonTheSchemaAcceptsUnderTheShortKey(Sample sample, String key) throws IOException {
        var artefacts = artefacts(sample.datatype());
        var model = Rio.parse(new StringReader("""
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                <%s> a <%sRecord> ; <%s%s> %s ."""
                .formatted(FOCUS, EX, EX, key, sample.stored())), RDFFormat.TURTLE);
        assertThat(artefacts.validator().validate(model, Values.iri(FOCUS)).errors()).isEmpty();

        assertThat(artefacts.roundTripFailure(model, key)).isNull();
    }

    @Test
    void everyStoredLiteralTheValidatorAcceptsFramesToJsonTheSchemaAccepts() {
        var violations = new ArrayList<String>();
        for (var declared : DECLARED) {
            var artefacts = artefacts(declared);
            for (var key : KEYS) {
                STORED.forEach((stored, labels) -> labels.forEach(label -> {
                    var model = recordModel(key, LITERALS.createLiteral(label, stored));
                    if (artefacts.validator().validate(model, Values.iri(FOCUS)).isValid()) {
                        var failure = artefacts.roundTripFailure(model, key);
                        if (failure != null) {
                            violations.add("%s %s \"%s\"^^%s: %s".formatted(
                                    declared.getLocalName(), key, label, stored.getLocalName(), failure));
                        }
                    }
                }));
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void everyWrittenJsonTheValidatorAcceptsFramesBackToJsonTheSchemaAccepts() {
        var violations = new ArrayList<String>();
        for (var declared : DECLARED) {
            var artefacts = artefacts(declared);
            for (var key : KEYS) {
                for (var value : JSON_VALUES) {
                    var document = document(key, key.equals("many") ? "[" + value + "]" : value);
                    var model = artefacts.parse(document);
                    if (artefacts.validator().validate(model, Values.iri(FOCUS)).isValid()) {
                        var failure = artefacts.roundTripFailure(model, key);
                        if (failure != null) {
                            violations.add("%s %s %s: %s".formatted(declared.getLocalName(), key, value, failure));
                        }
                    }
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void schemaRejectsTheUnknownOffsetThatStrictDateTimeEnginesReject() {
        var artefacts = artefacts(XSD.DATETIME);

        assertThat(artefacts.schemaFailures(document("one", "\"2026-11-05T10:00:00-00:00\""))).isNotEmpty();
        assertThat(artefacts.schemaFailures(document("one", "\"2026-11-05T10:00:00+00:00\""))).isEmpty();
        assertThat(artefacts.schemaFailures(document("one", "\"2026-11-05T10:00:00-00:30\""))).isEmpty();
    }

    @ParameterizedTest(name = "{1}^^{2} for {0}")
    @CsvSource(delimiter = '|', value = {
            "integer | 9223372036854775808  | integer | 64-bit integer",
            "integer | ' 5'                 | integer | 64-bit integer",
            "double  | 100000000000000000000 | integer | 64-bit integer",
            "double  | 5.0                  | integer | Not a valid http://www.w3.org/2001/XMLSchema#integer",
            "double  | INF                  | double  | finite number",
            "double  | NaN                  | double  | finite number",
            "double  | 1e400                | double  | finite number",
            "float   | INF                  | float   | finite number",
            "float   | 1e308                | double  | Not a valid http://www.w3.org/2001/XMLSchema#float",
            "boolean | 1                    | boolean | true or false",
            "boolean | 0                    | boolean | true or false",
            "dateTime | 2026-11-05T10:00:00 | dateTime | does not match",
            "dateTime | 2026-11-05T24:00:00Z | dateTime | does not match",
            "dateTime | 2026-11-05T10:00:00-00:00 | dateTime | does not match",
            "nonNegativeInteger | -0      | nonNegativeInteger | does not match"})
    void validatorRejectsALiteralThatCannotFrameWithItsReason(String declared, String label, String stored,
                                                              String reason) {
        var artefacts = artefacts(Values.iri(XSD_NS + declared));
        var model = recordModel("one", LITERALS.createLiteral(label, Values.iri(XSD_NS + stored)));

        var errors = artefacts.validator().validate(model, Values.iri(FOCUS)).errors();

        assertThat(errors).singleElement().satisfies(error -> {
            assertThat(error.kind()).isEqualTo(ErrorKind.UNPARSEABLE);
            assertThat(error.message()).contains(reason);
        });
    }

    private static Map<IRI, List<String>> stored() {
        var stored = new LinkedHashMap<IRI, List<String>>();
        stored.put(XSD.STRING, List.of("Ada", "", "42", "true", "a\"b\\c\n"));
        stored.put(XSD.BOOLEAN, List.of("true", "false", "1", "0", " true", "TRUE", "maybe"));
        stored.put(XSD.INTEGER, List.of("42", "-7", "0", "+5", "007", " 5", "5 ", "5.0", "abc",
                "9223372036854775807", "9223372036854775808", "-9223372036854775809", "100000000000000000000",
                "123456789012345678901234567890"));
        stored.put(XSD.LONG, List.of("9000000000", "-1", "+7", "9223372036854775807", "9223372036854775808", "abc"));
        stored.put(XSD.INT, List.of("7", " 7", "-2147483648", "2147483647", "2147483648", "abc"));
        stored.put(XSD.DOUBLE, List.of("1.5", " 1.5", "5", "1.0E0", "1.5E300", "-0.0", "INF", "+INF", "-INF", "NaN",
                "1e400", "1.5f", "0x1p3", "Infinity", "abc"));
        stored.put(XSD.FLOAT, List.of("1.5", "5", "3.4028235E38", "1.0E39", "INF", "NaN", "0.1", "abc"));
        stored.put(XSD.DECIMAL, List.of("12.50", "-0.5", ".5", "5.", "5", " 1.5", "1e3", "abc", "12.5.6"));
        stored.put(XSD.NON_NEGATIVE_INTEGER, List.of("0", "8", "+8", " 8", "-0", "-1", "18446744073709551616", "abc"));
        stored.put(XSD.POSITIVE_INTEGER, List.of("1", "8", "+08", "0", "-1", "abc"));
        stored.put(XSD.NON_POSITIVE_INTEGER, List.of("0", "-8", "-0", "+0", "1", "abc"));
        stored.put(XSD.NEGATIVE_INTEGER, List.of("-1", "-8", "-08", "0", "abc"));
        stored.put(XSD.UNSIGNED_LONG, List.of("0", "+7", "18446744073709551615", "18446744073709551616", "-1", "abc"));
        stored.put(XSD.UNSIGNED_INT, List.of("0", "4294967295", "4294967296", "-1"));
        stored.put(XSD.UNSIGNED_SHORT, List.of("0", "65535", "65536"));
        stored.put(XSD.UNSIGNED_BYTE, List.of("0", "255", "256"));
        stored.put(XSD.SHORT, List.of("-32768", "32767", " 7", "32768", "-32769"));
        stored.put(XSD.BYTE, List.of("-128", "127", "128", "-129"));
        stored.put(XSD.DATETIME, List.of("2026-11-05T10:00:00Z", "2026-11-05T10:00:00+01:00",
                "2026-11-05T10:00:00+14:00", "2026-11-05T10:00:00+00:00", "2026-11-05T10:00:00-00:00",
                "2026-11-05T10:00:00-00:30", "2026-11-05T10:00:00.123Z", "2026-11-05T10:00:00.123456789012Z",
                "2026-11-05T10:00:00", "2026-11-05T24:00:00Z", "10000-11-05T10:00:00Z", "-0001-11-05T10:00:00Z",
                " 2026-11-05T10:00:00Z", "2026-11-05", "notadate", "2026-13-45T25:00:00Z"));
        stored.put(XSD.DATE, List.of("2026-11-03", "2026-11-03Z", "2026-02-30", "11/03/2026"));
        stored.put(XSD.ANYURI, List.of("https://example.org/x", "relative/path", "not a uri", ""));
        stored.put(XSD.GYEAR, List.of("2026", "-0001", "20260", "abcd"));
        stored.put(RDF.JSON, List.of("{\"a\":1}", "[1,2]", "\"s\"", "42", "true", "null", "{\"a\":", "1 2", ""));
        stored.put(XSD.TIME, List.of("10:00:00", "10:00:00Z", "10:00:00.5+01:00", "25:00:00", "10:00"));
        stored.put(XSD.GYEARMONTH, List.of("2026-11", "2026-13", "2026"));
        stored.put(XSD.DURATION, List.of("P1Y2M3DT4H5M6S", "PT0S", "P", "1 day"));
        stored.put(XSD.BASE64BINARY, List.of("SGVsbG8=", "SGVsbG8", "!!!"));
        stored.put(XSD.HEXBINARY, List.of("0FB7", "xyz"));
        stored.put(XSD.GMONTH, List.of("--11", "--13"));
        stored.put(XSD.GDAY, List.of("---03", "---32"));
        stored.put(XSD.GMONTHDAY, List.of("--11-03", "--13-40"));
        stored.put(XSD.NORMALIZEDSTRING, List.of("a b", "a\tb"));
        stored.put(XSD.TOKEN, List.of("a b", " a  b "));
        stored.put(XSD.LANGUAGE, List.of("en", "en-US", "!!"));
        stored.put(XSD.DATETIMESTAMP, List.of("2026-11-05T10:00:00Z", "2026-11-05T10:00:00"));
        stored.put(RDF.HTML, List.of("<b>x</b>"));
        stored.put(Values.iri(EX + "Custom"), List.of("c"));
        return stored;
    }

    private static Model recordModel(String key, Literal value) {
        var model = new LinkedHashModel();
        model.add(Values.iri(FOCUS), RDF.TYPE, Values.iri(EX + "Record"));
        model.add(Values.iri(FOCUS), Values.iri(EX + key), value);
        return model;
    }

    private static String document(String key, String value) {
        return """
                {"@id": "%s", "@type": "Record", "%s": %s}""".formatted(FOCUS, key, value);
    }

    private static Artefacts artefacts(IRI datatype) {
        return ARTEFACTS.computeIfAbsent(datatype, Artefacts::of);
    }

    private record Artefacts(JsonObject context, Map<Bundling, Schema> schemas, ShapeValidator validator) {

        private static final ValidatorConfig FORMATS = new ValidatorConfig(FormatValidationPolicy.ALWAYS);

        static Artefacts of(IRI datatype) {
            var ontology = ontology(datatype);
            var schemas = new LinkedHashMap<Bundling, Schema>();
            for (var bundling : Bundling.values()) {
                var schema = new JsonSchemaGenerator().schemas(ontology, bundling).get(SHAPE);
                schemas.put(bundling, new SchemaLoader(schema.toString(),
                        URI.create("https://client.example/schemas/Record.schema.json")).load());
            }
            return new Artefacts(new JsonLdContextGenerator().contexts(ontology).get(SHAPE), schemas,
                    ShapeValidator.of(ontology));
        }

        List<String> schemaFailures(String document) {
            var failures = new ArrayList<String>();
            schemas.forEach((bundling, schema) -> {
                var failure = Validator.create(schema, FORMATS).validate(new JsonParser(document).parse());
                if (failure != null) {
                    failures.add(bundling + " schema rejects " + document + ": " + failure.getMessage());
                }
            });
            return failures;
        }

        String roundTripFailure(Model model, String key) {
            JsonObject framed;
            try {
                framed = frame(model);
            } catch (RuntimeException e) {
                return "framing throws " + e;
            }
            if (!framed.containsKey(key)) {
                return "framed without the short key: " + framed;
            }
            var failures = schemaFailures(Json.createObjectBuilder(framed).remove("@context").build().toString());
            return failures.isEmpty() ? null : String.join("; ", failures);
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

        private static ParsedOntology ontology(IRI datatype) {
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
            try {
                return new OntologyParser().parse(new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8)),
                        RDFFormat.TURTLE, EX);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
