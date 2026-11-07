package org.hypersona.sdk.rdf.jsonld;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.apicatalog.rdf.model.RdfQuad;
import com.apicatalog.rdf.model.RdfTerm;
import com.apicatalog.rdf.primitive.LangString;
import com.apicatalog.rdf.primitive.Literal;
import com.apicatalog.rdf.primitive.Quad;
import com.apicatalog.rdf.primitive.Resource;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonStructure;
import jakarta.json.JsonValue;
import java.io.StringReader;
import java.math.BigInteger;
import java.util.List;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.eclipse.rdf4j.model.util.Models;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.ModelWithId;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter.JsonStructureContext;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Slf4j
class RdfToJsonLdConverterTest {
  private RdfToJsonLdConverter converter = JsonLdHelper.getRdfConverter();

  @Nested
  class Convert {

    @Test
    void convertsRdfToJson() {
      var rdf = new OrderedQuadDataset();
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          Resource.createIRI("https://www.w3.org/2018/credentials#VerifiableCredential"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          Resource.createIRI("https://www.w3.org/ns/credentials/examples#ExampleDegreeCredential"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://www.w3.org/2018/credentials#issuer",
            Resource.createIRI("did:example:6fb1f712ebe12c27cc26eebfe11"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://www.w3.org/2018/credentials#validFrom",
            Literal.of("2010-01-01T19:23:24Z", "http://www.w3.org/2001/XMLSchema#dateTime"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://www.w3.org/2018/credentials#credentialSubject",
            Resource.createIRI("https://subject.example/subject/3921"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://www.w3.org/2018/credentials#credentialStatus",
            Resource.createIRI("https://university.example/credentials/status/3#94567"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://w3id.org/security#proof", Resource.createBlankNode("_:b0"), null));

        // credentialSubject -> degree
        rdf.add(quad("https://subject.example/subject/3921",
            "https://www.w3.org/ns/credentials/examples#degree",
            Resource.createBlankNode("_:b2"), null));
        rdf.add(quad("_:b2",
            "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
            Resource.createIRI("https://www.w3.org/ns/credentials/examples#ExampleBachelorDegree"), null));
        rdf.add(quad("_:b2",
            "https://schema.org/name",
            Literal.of("Bachelor of Science and Arts", "http://www.w3.org/2001/XMLSchema#string"), null));

        // credentialStatus
        rdf.add(quad("https://university.example/credentials/status/3#94567",
            "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
            Resource.createIRI("https://www.w3.org/ns/credentials/status#BitstringStatusListEntry"), null));
        rdf.add(quad("https://university.example/credentials/status/3#94567",
            "https://www.w3.org/ns/credentials/status#statusListCredential",
            Resource.createIRI("https://university.example/credentials/status/3"), null));
        rdf.add(quad("https://university.example/credentials/status/3#94567",
            "https://www.w3.org/ns/credentials/status#statusListIndex",
            Literal.of("94567", "http://www.w3.org/2001/XMLSchema#string"), null));
        rdf.add(quad("https://university.example/credentials/status/3#94567",
            "https://www.w3.org/ns/credentials/status#statusPurpose",
            Literal.of("revocation", "http://www.w3.org/2001/XMLSchema#string"), null));

        // proof graph (_:b0)
        rdf.add(quad("_:b1",
            "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
            Resource.createIRI("https://w3id.org/security#DataIntegrityProof"), "_:b0"));
        rdf.add(quad("_:b1",
            "http://purl.org/dc/terms/created",
            Literal.of("2021-11-13T18:19:39Z", "http://www.w3.org/2001/XMLSchema#dateTime"), "_:b0"));
        rdf.add(quad("_:b1",
            "https://w3id.org/security#cryptosuite",
            Literal.of("eddsa-rdfc-2022", "https://w3id.org/security#cryptosuiteString"), "_:b0"));
        rdf.add(quad("_:b1",
            "https://w3id.org/security#proofPurpose",
            Resource.createIRI("https://w3id.org/security#assertionMethod"), "_:b0"));
        rdf.add(quad("_:b1",
            "https://w3id.org/security#proofValue",
            Literal.of("z58DAdFfa9SkqZMVPxAQp...jQCrfFPP2oumHKtz", "https://w3id.org/security#multibase"), "_:b0"));
        rdf.add(quad("_:b1",
            "https://w3id.org/security#verificationMethod",
            Resource.createIRI("https://university.example/issuers/14#key-1"), "_:b0"));


      var context = JsonStructureContext.of(Json.createArrayBuilder()
          .add("https://www.w3.org/ns/credentials/v2")
          .add("https://www.w3.org/ns/credentials/examples/v2")
          .build());

      var result = converter.convert(rdf, "urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01", context);

      var expected = Json.createReader(new StringReader("""
          {
                "@context": [
                  "https://www.w3.org/ns/credentials/v2",
                  "https://www.w3.org/ns/credentials/examples/v2"
                ],
                "id": "urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
                "type": [
                  "VerifiableCredential",
                  "ExampleDegreeCredential"
                ],
                "issuer": "did:example:6fb1f712ebe12c27cc26eebfe11",
                "validFrom": "2010-01-01T19:23:24Z",
                "credentialSubject": {
                  "id": "https://subject.example/subject/3921",
                  "degree": {
                    "type": "ExampleBachelorDegree",
                    "name": "Bachelor of Science and Arts"
                  }
                },
                "proof": {
                  "type": "DataIntegrityProof",
                  "cryptosuite": "eddsa-rdfc-2022",
                  "created": "2021-11-13T18:19:39Z",
                  "verificationMethod": "https://university.example/issuers/14#key-1",
                  "proofPurpose": "assertionMethod",
                  "proofValue": "z58DAdFfa9SkqZMVPxAQp...jQCrfFPP2oumHKtz"
                },
                "credentialStatus": {
                  "id": "https://university.example/credentials/status/3#94567",
                  "type": "BitstringStatusListEntry",
                  "statusPurpose": "revocation",
                  "statusListIndex": "94567",
                  "statusListCredential": "https://university.example/credentials/status/3"
                }
              }
          """)).read();

      assertThat(result, is(equalTo(expected)));
    }

    @Test
    void convertsRdfWithOnlyDefaultGraph() {
      var rdf = new OrderedQuadDataset();
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          Resource.createIRI("https://www.w3.org/2018/credentials#VerifiableCredential"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          Resource.createIRI("https://www.w3.org/ns/credentials/examples#ExampleDegreeCredential"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "https://www.w3.org/2018/credentials#issuer",
          Resource.createIRI("did:example:6fb1f712ebe12c27cc26eebfe11"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "https://www.w3.org/2018/credentials#validFrom",
          Literal.of("2010-01-01T19:23:24Z", "http://www.w3.org/2001/XMLSchema#dateTime"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "https://www.w3.org/2018/credentials#credentialSubject",
          Resource.createIRI("https://subject.example/subject/3921"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "https://www.w3.org/2018/credentials#credentialStatus",
          Resource.createIRI("https://university.example/credentials/status/3#94567"), null));

      // credentialSubject -> degree
      rdf.add(quad("https://subject.example/subject/3921",
          "https://www.w3.org/ns/credentials/examples#degree",
          Resource.createBlankNode("_:b2"), null));
      rdf.add(quad("_:b2",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          Resource.createIRI("https://www.w3.org/ns/credentials/examples#ExampleBachelorDegree"), null));
      rdf.add(quad("_:b2",
          "https://schema.org/name",
          Literal.of("Bachelor of Science and Arts", "http://www.w3.org/2001/XMLSchema#string"), null));

      // credentialStatus
      rdf.add(quad("https://university.example/credentials/status/3#94567",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          Resource.createIRI("https://www.w3.org/ns/credentials/status#BitstringStatusListEntry"), null));
      rdf.add(quad("https://university.example/credentials/status/3#94567",
          "https://www.w3.org/ns/credentials/status#statusListCredential",
          Resource.createIRI("https://university.example/credentials/status/3"), null));
      rdf.add(quad("https://university.example/credentials/status/3#94567",
          "https://www.w3.org/ns/credentials/status#statusListIndex",
          Literal.of("94567", "http://www.w3.org/2001/XMLSchema#string"), null));
      rdf.add(quad("https://university.example/credentials/status/3#94567",
          "https://www.w3.org/ns/credentials/status#statusPurpose",
          Literal.of("revocation", "http://www.w3.org/2001/XMLSchema#string"), null));

      var context = JsonStructureContext.of(Json.createArrayBuilder()
          .add("https://www.w3.org/ns/credentials/v2")
          .add("https://www.w3.org/ns/credentials/examples/v2")
          .build());

      var result = converter.convert(rdf, "urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01", context);

      var expected = Json.createReader(new StringReader("""
          {
                "@context": [
                  "https://www.w3.org/ns/credentials/v2",
                  "https://www.w3.org/ns/credentials/examples/v2"
                ],
                "id": "urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
                "type": [
                  "VerifiableCredential",
                  "ExampleDegreeCredential"
                ],
                "issuer": "did:example:6fb1f712ebe12c27cc26eebfe11",
                "validFrom": "2010-01-01T19:23:24Z",
                "credentialSubject": {
                  "id": "https://subject.example/subject/3921",
                  "degree": {
                    "type": "ExampleBachelorDegree",
                    "name": "Bachelor of Science and Arts"
                  }
                },
                "credentialStatus": {
                  "id": "https://university.example/credentials/status/3#94567",
                  "type": "BitstringStatusListEntry",
                  "statusPurpose": "revocation",
                  "statusListIndex": "94567",
                  "statusListCredential": "https://university.example/credentials/status/3"
                }
              }            
          """)).read();

      assertThat(result, is(equalTo(expected)));
    }

    @Test
    void convertsModelWithId() {
      var vf = SimpleValueFactory.getInstance();
      var subjectIri = vf.createIRI("https://www.w3.org/2018/credentials#VerifiableCredential");
      var model = new ModelBuilder()
          .add("https://example.org/credential/1",
              "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
              subjectIri)
          .build();
      var idResource = vf.createIRI("https://www.w3.org/ns/credentials/v2");
      ModelWithId modelWithId = new ModelWithId() {
        @Override
        public org.eclipse.rdf4j.model.Model getModel() {
          return model;
        }

        @Override
        public org.eclipse.rdf4j.model.Resource getIdResource() {
          return idResource;
        }
      };
      var context = JsonStructureContext.of(
          Json.createArrayBuilder()
              .add("https://www.w3.org/ns/credentials/v2")
              .build());

      var result = converter.convert(modelWithId, context);

      assertNotNull(result);
    }
  }

  @Nested
  class ContextBuilding {

    @Test
    void buildsContextFromSingleUri() {
      var ctx = converter.contextBuilder()
          .addContext("https://www.w3.org/ns/credentials/v2")
          .build();

      assertNotNull(ctx);
      assertNotNull(ctx.asJson());
    }

    @Test
    void buildsContextFromMultipleUris() {
      var ctx = converter.contextBuilder()
          .addContext("https://www.w3.org/ns/credentials/v2")
          .addContext("https://www.w3.org/ns/credentials/examples/v2")
          .build();

      assertNotNull(ctx);
      assertNotNull(ctx.asJson());
    }

    @Test
    void shouldKeepContextsInInsertionOrder() {
      // given
      var builder = converter.contextBuilder();
      var uris = java.util.stream.IntStream.range(0, 20).mapToObj(i -> "https://example.org/ctx/" + i).toList();

      // when
      uris.forEach(builder::addContext);
      var ctx = builder.build();

      // then
      var actual = ctx.asJson().asJsonArray().getValuesAs(jakarta.json.JsonString.class).stream()
          .map(jakarta.json.JsonString::getString).toList();
      assertThat(actual, is(equalTo(uris)));
    }

    @Test
    void buildsContextFromJavaUri() {
      var ctx = converter.contextBuilder()
          .addContext(java.net.URI.create("https://www.w3.org/ns/credentials/v2"))
          .build();

      assertNotNull(ctx);
      assertNotNull(ctx.asJson());
    }
  }

  @Nested
  class Expanded {

    @Test
    void generatesExpandedJsonLd() {
      var rdf = new OrderedQuadDataset();
      rdf.add(quad("https://example.org/person/1", "http://www.schema.org/name",
          Literal.of("test person", "http://www.w3.org/2001/XMLSchema#string"), null));

      var result = converter.expanded(rdf);

      var expected = Json.createReader(new StringReader("""
          [
            {
              "@id": "https://example.org/person/1",
              "http://www.schema.org/name": [
                {
                  "@value": "test person"
                }
              ]
            }
          ]
          """)).readArray();

      assertThat(result, is(equalTo(expected)));
    }
  }

  @Nested
  class NativeTypes {

    private static final String XSD = "http://www.w3.org/2001/XMLSchema#";

    private OrderedQuadDataset typedLiterals() {
      var rdf = new OrderedQuadDataset();
      rdf.add(quad("https://example.org/r/1", "urn:p:size", Literal.of("47", XSD + "integer"), null));
      rdf.add(quad("https://example.org/r/1", "urn:p:flag", Literal.of("true", XSD + "boolean"), null));
      rdf.add(quad("https://example.org/r/1", "urn:p:ratio", Literal.of("4.5E0", XSD + "double"), null));
      rdf.add(quad("https://example.org/r/1", "urn:p:modified",
          Literal.of("2025-11-24T12:00:00Z", XSD + "dateTime"), null));
      return rdf;
    }

    @Test
    void shouldKeepTypedLiteralsByDefault() {
      // given
      var rdf = typedLiterals();

      // when
      var result = converter.expanded(rdf);

      // then
      var node = result.getJsonObject(0);
      assertThat(converter.isUseNativeTypes(), is(false));
      assertThat(node.getJsonArray("urn:p:size").getJsonObject(0), is(equalTo(json("""
          {"@value": "47", "@type": "http://www.w3.org/2001/XMLSchema#integer"}"""))));
      assertThat(node.getJsonArray("urn:p:flag").getJsonObject(0), is(equalTo(json("""
          {"@value": "true", "@type": "http://www.w3.org/2001/XMLSchema#boolean"}"""))));
    }

    @Test
    void shouldEmitJsonNativesWhenNativeTypesEnabled() {
      // given
      var nativeConverter = new RdfToJsonLdConverter(null, true);

      // when
      var result = nativeConverter.expanded(typedLiterals());

      // then
      var node = result.getJsonObject(0);
      assertThat(node.getJsonArray("urn:p:size").getJsonObject(0), is(equalTo(json("""
          {"@value": 47}"""))));
      assertThat(node.getJsonArray("urn:p:flag").getJsonObject(0), is(equalTo(json("""
          {"@value": true}"""))));
      assertThat(node.getJsonArray("urn:p:ratio").getJsonObject(0), is(equalTo(json("""
          {"@value": 4.5}"""))));
      assertThat(node.getJsonArray("urn:p:modified").getJsonObject(0), is(equalTo(json("""
          {"@value": "2025-11-24T12:00:00Z", "@type": "http://www.w3.org/2001/XMLSchema#dateTime"}"""))));
    }

    @Test
    void shouldFrameJsonNativesWhenNativeTypesEnabled() {
      // given
      var nativeConverter = converter.withNativeTypes(true);

      // when
      var result = nativeConverter.convert(typedLiterals(), "https://example.org/r/1",
          JsonStructureContext.of(Json.createArrayBuilder().build()));

      // then
      assertThat(nativeConverter.isUseNativeTypes(), is(true));
      assertThat(result.asJsonObject().get("urn:p:size"), is(equalTo(Json.createValue(47))));
      assertThat(result.asJsonObject().get("urn:p:flag"), is(equalTo(jakarta.json.JsonValue.TRUE)));
    }

    @Test
    void shouldKeepTypedLiteralsWhenNativeTypesSwitchedOff() {
      // given
      var nativeConverter = new RdfToJsonLdConverter(null, true);

      // when
      var switchedOff = nativeConverter.withNativeTypes(false);
      var result = switchedOff.expanded(typedLiterals());

      // then
      assertThat(switchedOff.isUseNativeTypes(), is(false));
      assertThat(result.getJsonObject(0).getJsonArray("urn:p:size").getJsonObject(0), is(equalTo(json("""
          {"@value": "47", "@type": "http://www.w3.org/2001/XMLSchema#integer"}"""))));
    }

    @Test
    void shouldKeepLanguageTagWhenNativeTypesEnabled() {
      // given
      var nativeConverter = new RdfToJsonLdConverter(null, true);
      var rdf = new OrderedQuadDataset();
      rdf.add(quad("https://example.org/r/1", "urn:p:greeting", LangString.of("Bonjour", "http://www.w3.org/1999/02/22-rdf-syntax-ns#langString", "fr"), null));

      // when
      var result = nativeConverter.expanded(rdf);

      // then
      assertThat(result.getJsonObject(0).getJsonArray("urn:p:greeting").getJsonObject(0), is(equalTo(json("""
          {"@value": "Bonjour", "@language": "fr"}"""))));
    }

    @Test
    void shouldRoundTripLanguageTaggedStringWhenNativeTypesEnabled() {
      // given
      var vf = SimpleValueFactory.getInstance();
      var subject = vf.createIRI("https://example.org/r/1");
      var model = new ModelBuilder()
          .subject(subject)
          .add("urn:p:greeting", vf.createLiteral("Bonjour", "fr"))
          .add("urn:p:size", vf.createLiteral(BigInteger.valueOf(47)))
          .build();

      // when
      var written = converter.withNativeTypes(true)
          .convert(RdfUtils.fromModel(model), subject, JsonStructureContext.of(Json.createArrayBuilder().build()));
      var parsed = JsonLdHelper.getJsonLdToRdfConverter().toRdf4jModel(written.toString());

      // then
      assertThat(Models.isomorphic(parsed, model), is(true));
    }

    private static jakarta.json.JsonObject json(String value) {
      return Json.createReader(new StringReader(value)).readObject();
    }
  }

  @Nested
  class LosslessRoundTrip {

    private static final String SUBJECT = "https://example.org/r/1";
    private static final String PREDICATE = "urn:p:v";
    private static final String INTEGER = XSD.INTEGER.stringValue();
    private static final String DOUBLE = XSD.DOUBLE.stringValue();
    private final RdfToJsonLdConverter nativeConverter = new RdfToJsonLdConverter(null, true);

    static Stream<Arguments> terms() {
      var bool = XSD.BOOLEAN.stringValue();
      return Stream.of(
          term(bool, "true", true),
          term(bool, "false", true),
          term(bool, "TRUE", false),
          term(bool, "False", false),
          term(bool, "1", false),
          term(bool, "0", false),
          term(INTEGER, "0", true),
          term(INTEGER, "42", true),
          term(INTEGER, "-17", true),
          term(INTEGER, Long.toString(Long.MAX_VALUE), true),
          term(INTEGER, Long.toString(Long.MIN_VALUE), true),
          term(INTEGER, "99999999999999999999", true),
          term(INTEGER, BigInteger.TEN.pow(21).subtract(BigInteger.ONE).toString(), true),
          term(INTEGER, BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE).toString(), true),
          term(INTEGER, BigInteger.valueOf(Long.MIN_VALUE).subtract(BigInteger.ONE).toString(), true),
          term(INTEGER, BigInteger.TEN.pow(21).negate().toString(), true),
          term(INTEGER, "007", false),
          term(INTEGER, "00", false),
          term(INTEGER, "+5", false),
          term(INTEGER, "-0", false),
          term(INTEGER, " 5", false),
          term(INTEGER, BigInteger.TEN.pow(21).toString(), false),
          term(INTEGER, "123456789012345678901234567890", false),
          term(INTEGER, "abc", false),
          term(INTEGER, "5.0", false),
          term(DOUBLE, "4.5E0", true),
          term(DOUBLE, "1.5E0", true),
          term(DOUBLE, "-2.25E0", true),
          term(DOUBLE, "1.5E300", true),
          term(DOUBLE, "1.5", false),
          term(DOUBLE, "5", false),
          term(DOUBLE, "1.0E0", false),
          term(DOUBLE, "-0.0", false),
          term(DOUBLE, "-0.0E0", false),
          term(DOUBLE, "1.50E0", false),
          term(DOUBLE, "1.5e0", false),
          term(DOUBLE, "+1.5E0", false),
          term(DOUBLE, "NaN", false),
          term(DOUBLE, "INF", false),
          term(DOUBLE, "-INF", false),
          term(DOUBLE, "+INF", false),
          term(DOUBLE, "1e400", false),
          term(DOUBLE, "x", false),
          term(XSD.STRING.stringValue(), "47", false),
          term(XSD.DECIMAL.stringValue(), "1.50", false),
          term(XSD.DATETIME.stringValue(), "2025-11-24T12:00:00Z", false));
    }

    static Stream<Arguments> titaniumExtras() {
      return Stream.of(
          extra(XSD.INT.stringValue(), "7", true, INTEGER, "7"),
          extra(XSD.INT.stringValue(), "007", false, XSD.INT.stringValue(), "007"),
          extra(XSD.INT.stringValue(), "+7", false, XSD.INT.stringValue(), "+7"),
          extra(XSD.LONG.stringValue(), "9000000000", true, INTEGER, "9000000000"),
          extra(XSD.LONG.stringValue(), "+7", false, XSD.LONG.stringValue(), "+7"),
          extra(XSD.LONG.stringValue(), Long.toString(Long.MAX_VALUE), true, INTEGER, Long.toString(Long.MAX_VALUE)),
          extra(XSD.FLOAT.stringValue(), "1.5E0", true, DOUBLE, "1.5E0"),
          extra(XSD.FLOAT.stringValue(), "1.5", false, XSD.FLOAT.stringValue(), "1.5"),
          extra(XSD.FLOAT.stringValue(), "INF", false, XSD.FLOAT.stringValue(), "INF"));
    }

    @ParameterizedTest(name = "{0} \"{1}\" native={2}")
    @MethodSource("terms")
    void aNativeNumberParsesBackToTheSameTerm(String datatype, String lexical, boolean nativeValue) {
      var model = model(datatype, lexical);
      var expanded = nativeConverter.expanded(RdfUtils.fromModel(model));
      var readBack = parsed(expanded);

      assertThat(expanded.toString(), isNative(value(expanded)), is(nativeValue));
      assertThat(expanded + " -> " + readBack,
          Models.object(readBack).orElseThrow(),
          is(equalTo(Models.object(model).orElseThrow())));
    }

    @ParameterizedTest(name = "{0} \"{1}\" native={2}")
    @MethodSource("titaniumExtras")
    void intLongAndFloatUseTheSameLexicalRule(String datatype, String lexical, boolean nativeValue,
                                              String readBackDatatype, String readBackLexical) {
      var model = model(datatype, lexical);
      var expanded = nativeConverter.expanded(RdfUtils.fromModel(model));
      var value = value(expanded);
      var parsed = parsed(expanded);
      var expected = model(readBackDatatype, readBackLexical);

      assertThat(expanded.toString(), isNative(value), is(nativeValue));
      assertThat(expanded + " -> " + parsed,
          Models.object(parsed).orElseThrow(),
          is(equalTo(Models.object(expected).orElseThrow())));
    }

    @Test
    void convertsLosslessValuesInsideANestedNodeAndLeavesTheOthers() {
      var vf = SimpleValueFactory.getInstance();
      var child = vf.createBNode();
      var model = new ModelBuilder()
          .subject(SUBJECT)
          .add("urn:p:child", child)
          .subject(child)
          .add("urn:p:size", vf.createLiteral("47", XSD.INTEGER))
          .add("urn:p:code", vf.createLiteral("007", XSD.INTEGER))
          .build();

      var expanded = nativeConverter.expanded(RdfUtils.fromModel(model));

      var nested = expanded.getValuesAs(JsonObject.class).stream()
          .filter(node -> node.containsKey("urn:p:size"))
          .findFirst()
          .orElseThrow();
      assertThat(nested.getJsonArray("urn:p:size").getJsonObject(0).getInt("@value"), is(47));
      assertThat(nested.getJsonArray("urn:p:code").getJsonObject(0).getString("@value"), is("007"));
      assertThat(nested.getJsonArray("urn:p:code").getJsonObject(0).getString("@type"), is(INTEGER));
      assertThat(Models.isomorphic(parsed(expanded), model), is(true));
    }

    @Test
    void framedDocumentParsesBackToTheSameTerms() {
      var vf = SimpleValueFactory.getInstance();
      var subject = vf.createIRI(SUBJECT);
      var model = new ModelBuilder()
          .subject(subject)
          .add("urn:p:size", vf.createLiteral("47", XSD.INTEGER))
          .add("urn:p:code", vf.createLiteral("007", XSD.INTEGER))
          .add("urn:p:big", vf.createLiteral("99999999999999999999", XSD.INTEGER))
          .add("urn:p:huge", vf.createLiteral(BigInteger.TEN.pow(21).toString(), XSD.INTEGER))
          .add("urn:p:flag", vf.createLiteral("false", XSD.BOOLEAN))
          .add("urn:p:ratio", vf.createLiteral("4.5E0", XSD.DOUBLE))
          .add("urn:p:plain", vf.createLiteral("1.5", XSD.DOUBLE))
          .add("urn:p:greeting", vf.createLiteral("Bonjour", "fr"))
          .add("urn:p:payload", vf.createLiteral("{\"a\":1}",
              vf.createIRI("http://www.w3.org/1999/02/22-rdf-syntax-ns#JSON")))
          .build();

      var written = nativeConverter.convert(RdfUtils.fromModel(model), subject,
          JsonStructureContext.of(Json.createArrayBuilder().build()));
      var parsed = JsonLdHelper.getJsonLdToRdfConverter().toRdf4jModel(written.toString());

      assertThat(written + " -> " + parsed, Models.isomorphic(parsed, model), is(true));
      var json = written.asJsonObject();
      assertThat(json.getInt("urn:p:size"), is(47));
      assertThat(json.get("urn:p:flag"), is(JsonValue.FALSE));
      assertThat(json.getJsonNumber("urn:p:big").bigIntegerValue().toString(), is("99999999999999999999"));
      assertThat(json.getJsonObject("urn:p:code").getString("@value"), is("007"));
      assertThat(json.getJsonObject("urn:p:huge").getString("@value"), is(BigInteger.TEN.pow(21).toString()));
      assertThat(json.getJsonObject("urn:p:plain").getString("@value"), is("1.5"));
      assertThat(json.getJsonObject("urn:p:greeting").getString("@language"), is("fr"));
    }

    private static Arguments term(String datatype, String lexical, boolean nativeValue) {
      return Arguments.of(datatype, lexical, nativeValue);
    }

    private static Arguments extra(String datatype, String lexical, boolean nativeValue,
                                   String readBackDatatype, String readBackLexical) {
      return Arguments.of(datatype, lexical, nativeValue, readBackDatatype, readBackLexical);
    }

    private static Model model(String datatype, String lexical) {
      var vf = SimpleValueFactory.getInstance();
      return new ModelBuilder()
          .subject(SUBJECT)
          .add(PREDICATE, vf.createLiteral(lexical, vf.createIRI(datatype)))
          .build();
    }

    private JsonObject value(JsonArray expanded) {
      return expanded.getJsonObject(0).getJsonArray(PREDICATE).getJsonObject(0);
    }

    private static boolean isNative(JsonObject value) {
      return !value.containsKey("@type")
          && value.get("@value").getValueType() != JsonValue.ValueType.STRING;
    }

    private static Model parsed(JsonStructure expanded) {
      return JsonLdHelper.getJsonLdToRdfConverter().toRdf4jModel(expanded.toString());
    }
  }

  @Nested
  class DocumentContext {

    private static final String PERSON = "https://example.org/ns#ada";
    private static final String ADDRESS = "_:address";

    @Test
    void emitsSingleDeclaredContextAsStringAndEmbedsNestedNode() {
      var result = frame(List.of("https://example.org/contexts/person.jsonld")).asJsonObject();

      assertThat(result.getString("@context"), is("https://example.org/contexts/person.jsonld"));
      assertThat(result.getJsonObject("address").getString("city"), is("Ghent"));
    }

    @Test
    void emitsTwoDeclaredContextsAsArrayAndEmbedsNestedNode() {
      var result = frame(List.of("https://www.w3.org/ns/cid/v1", "https://www.w3.org/ns/lws/v1")).asJsonObject();

      assertThat(result.get("@context"), is(equalTo(Json.createArrayBuilder()
          .add("https://www.w3.org/ns/cid/v1")
          .add("https://www.w3.org/ns/lws/v1")
          .build())));
      assertThat(result.getJsonObject("address").getString("city"), is("Ghent"));
    }

    @Test
    void keepsTermMapWhenNoDocumentContextsAreDeclared() {
      var result = new RdfToJsonLdConverter(null).convert(person(), PERSON, JsonStructureContext.of(termMap()))
          .asJsonObject();

      assertThat(result.get("@context"), is(equalTo(termMap())));
      assertThat(result.getJsonObject("address").getString("city"), is("Ghent"));
    }

    private JsonStructure frame(List<String> documentContexts) {
      return new RdfToJsonLdConverter(null).convert(person(), PERSON,
          JsonStructureContext.of(termMap(), documentContexts));
    }

    private OrderedQuadDataset person() {
      var rdf = new OrderedQuadDataset();
      rdf.add(quad(PERSON, "https://example.org/ns#name", Literal.of("Ada", "http://www.w3.org/2001/XMLSchema#string"), null));
      rdf.add(quad(PERSON, "https://example.org/ns#address", Resource.createBlankNode(ADDRESS), null));
      rdf.add(quad(ADDRESS, "https://example.org/ns#city", Literal.of("Ghent", "http://www.w3.org/2001/XMLSchema#string"), null));
      return rdf;
    }

    private static JsonObject termMap() {
      return Json.createObjectBuilder()
          .add("name", "https://example.org/ns#name")
          .add("address", Json.createObjectBuilder()
              .add("@id", "https://example.org/ns#address")
              .add("@type", "@id"))
          .add("city", "https://example.org/ns#city")
          .build();
    }
  }

  private static RdfQuad quad(String subject, String predicate, RdfTerm object, String graph) {
    return Quad.of(toResource(subject),
        Resource.createIRI(predicate),
        object,
        graph == null ? null : toResource(graph));
  }

  private static Resource toResource(String value) {
    return value.startsWith("_:") ? Resource.createBlankNode(value) : Resource.createIRI(value);
  }
}
