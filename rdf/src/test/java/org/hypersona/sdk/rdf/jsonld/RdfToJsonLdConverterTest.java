package org.hypersona.sdk.rdf.jsonld;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonStructure;
import java.io.StringReader;
import java.math.BigInteger;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.eclipse.rdf4j.model.util.Models;
import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.ModelWithId;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter.JsonStructureContext;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@Slf4j
class RdfToJsonLdConverterTest {
  private static final ValueFactory VF = SimpleValueFactory.getInstance();

  private RdfToJsonLdConverter converter = JsonLdHelper.getRdfConverter();

  @Nested
  class Convert {

    @Test
    void convertsRdfToJson() {
      var rdf = new LinkedHashModel();
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          VF.createIRI("https://www.w3.org/2018/credentials#VerifiableCredential"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          VF.createIRI("https://www.w3.org/ns/credentials/examples#ExampleDegreeCredential"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://www.w3.org/2018/credentials#issuer",
            VF.createIRI("did:example:6fb1f712ebe12c27cc26eebfe11"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://www.w3.org/2018/credentials#validFrom",
            VF.createLiteral("2010-01-01T19:23:24Z", VF.createIRI("http://www.w3.org/2001/XMLSchema#dateTime")), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://www.w3.org/2018/credentials#credentialSubject",
            VF.createIRI("https://subject.example/subject/3921"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://www.w3.org/2018/credentials#credentialStatus",
            VF.createIRI("https://university.example/credentials/status/3#94567"), null));
        rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
            "https://w3id.org/security#proof", VF.createBNode("b0"), null));

        // credentialSubject -> degree
        rdf.add(quad("https://subject.example/subject/3921",
            "https://www.w3.org/ns/credentials/examples#degree",
            VF.createBNode("b2"), null));
        rdf.add(quad("_:b2",
            "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
            VF.createIRI("https://www.w3.org/ns/credentials/examples#ExampleBachelorDegree"), null));
        rdf.add(quad("_:b2",
            "https://schema.org/name",
            VF.createLiteral("Bachelor of Science and Arts", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));

        // credentialStatus
        rdf.add(quad("https://university.example/credentials/status/3#94567",
            "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
            VF.createIRI("https://www.w3.org/ns/credentials/status#BitstringStatusListEntry"), null));
        rdf.add(quad("https://university.example/credentials/status/3#94567",
            "https://www.w3.org/ns/credentials/status#statusListCredential",
            VF.createIRI("https://university.example/credentials/status/3"), null));
        rdf.add(quad("https://university.example/credentials/status/3#94567",
            "https://www.w3.org/ns/credentials/status#statusListIndex",
            VF.createLiteral("94567", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));
        rdf.add(quad("https://university.example/credentials/status/3#94567",
            "https://www.w3.org/ns/credentials/status#statusPurpose",
            VF.createLiteral("revocation", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));

        // proof graph (_:b0)
        rdf.add(quad("_:b1",
            "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
            VF.createIRI("https://w3id.org/security#DataIntegrityProof"), "_:b0"));
        rdf.add(quad("_:b1",
            "http://purl.org/dc/terms/created",
            VF.createLiteral("2021-11-13T18:19:39Z", VF.createIRI("http://www.w3.org/2001/XMLSchema#dateTime")), "_:b0"));
        rdf.add(quad("_:b1",
            "https://w3id.org/security#cryptosuite",
            VF.createLiteral("eddsa-rdfc-2022", VF.createIRI("https://w3id.org/security#cryptosuiteString")), "_:b0"));
        rdf.add(quad("_:b1",
            "https://w3id.org/security#proofPurpose",
            VF.createIRI("https://w3id.org/security#assertionMethod"), "_:b0"));
        rdf.add(quad("_:b1",
            "https://w3id.org/security#proofValue",
            VF.createLiteral("z58DAdFfa9SkqZMVPxAQp...jQCrfFPP2oumHKtz", VF.createIRI("https://w3id.org/security#multibase")), "_:b0"));
        rdf.add(quad("_:b1",
            "https://w3id.org/security#verificationMethod",
            VF.createIRI("https://university.example/issuers/14#key-1"), "_:b0"));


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
      var rdf = new LinkedHashModel();
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          VF.createIRI("https://www.w3.org/2018/credentials#VerifiableCredential"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          VF.createIRI("https://www.w3.org/ns/credentials/examples#ExampleDegreeCredential"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "https://www.w3.org/2018/credentials#issuer",
          VF.createIRI("did:example:6fb1f712ebe12c27cc26eebfe11"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "https://www.w3.org/2018/credentials#validFrom",
          VF.createLiteral("2010-01-01T19:23:24Z", VF.createIRI("http://www.w3.org/2001/XMLSchema#dateTime")), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "https://www.w3.org/2018/credentials#credentialSubject",
          VF.createIRI("https://subject.example/subject/3921"), null));
      rdf.add(quad("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
          "https://www.w3.org/2018/credentials#credentialStatus",
          VF.createIRI("https://university.example/credentials/status/3#94567"), null));

      // credentialSubject -> degree
      rdf.add(quad("https://subject.example/subject/3921",
          "https://www.w3.org/ns/credentials/examples#degree",
          VF.createBNode("b2"), null));
      rdf.add(quad("_:b2",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          VF.createIRI("https://www.w3.org/ns/credentials/examples#ExampleBachelorDegree"), null));
      rdf.add(quad("_:b2",
          "https://schema.org/name",
          VF.createLiteral("Bachelor of Science and Arts", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));

      // credentialStatus
      rdf.add(quad("https://university.example/credentials/status/3#94567",
          "http://www.w3.org/1999/02/22-rdf-syntax-ns#type",
          VF.createIRI("https://www.w3.org/ns/credentials/status#BitstringStatusListEntry"), null));
      rdf.add(quad("https://university.example/credentials/status/3#94567",
          "https://www.w3.org/ns/credentials/status#statusListCredential",
          VF.createIRI("https://university.example/credentials/status/3"), null));
      rdf.add(quad("https://university.example/credentials/status/3#94567",
          "https://www.w3.org/ns/credentials/status#statusListIndex",
          VF.createLiteral("94567", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));
      rdf.add(quad("https://university.example/credentials/status/3#94567",
          "https://www.w3.org/ns/credentials/status#statusPurpose",
          VF.createLiteral("revocation", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));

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
        public Model getModel() {
          return model;
        }

        @Override
        public Resource getIdResource() {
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
      var rdf = new LinkedHashModel();
      rdf.add(quad("https://example.org/person/1", "http://www.schema.org/name",
          VF.createLiteral("test person", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));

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

    private Model typedLiterals() {
      var rdf = new LinkedHashModel();
      rdf.add(quad("https://example.org/r/1", "urn:p:size", VF.createLiteral("47", VF.createIRI(XSD + "integer")), null));
      rdf.add(quad("https://example.org/r/1", "urn:p:flag", VF.createLiteral("true", VF.createIRI(XSD + "boolean")), null));
      rdf.add(quad("https://example.org/r/1", "urn:p:ratio", VF.createLiteral("4.5E0", VF.createIRI(XSD + "double")), null));
      rdf.add(quad("https://example.org/r/1", "urn:p:modified",
          VF.createLiteral("2025-11-24T12:00:00Z", VF.createIRI(XSD + "dateTime")), null));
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
      var rdf = new LinkedHashModel();
      rdf.add(quad("https://example.org/r/1", "urn:p:greeting", VF.createLiteral("Bonjour", "fr"), null));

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
          .convert(model, subject, JsonStructureContext.of(Json.createArrayBuilder().build()));
      var parsed = JsonLdHelper.getJsonLdToRdfConverter().toRdf4jModel(written.toString());

      // then
      assertThat(Models.isomorphic(parsed, model), is(true));
    }

    @Test
    void shouldKeepWhatNoJsonNumberOrBooleanCanSay() {
      // given
      var rdf = new LinkedHashModel();
      var values = List.of(
          VF.createLiteral("9223372036854775808", VF.createIRI(XSD + "integer")),
          VF.createLiteral("forty", VF.createIRI(XSD + "integer")),
          VF.createLiteral("INF", VF.createIRI(XSD + "double")),
          VF.createLiteral("1", VF.createIRI(XSD + "boolean")),
          VF.createLiteral("0", VF.createIRI(XSD + "boolean")));
      values.forEach(value -> rdf.add(quad("https://example.org/r/1", "urn:p:value", value, null)));

      // when
      var result = new RdfToJsonLdConverter(null, true).expanded(rdf);
      var parsed = JsonLdHelper.getJsonLdToRdfConverter().toRdf4jModel(result.toString());

      // then
      assertThat(parsed, is(equalTo(rdf)));
    }

    private static jakarta.json.JsonObject json(String value) {
      return Json.createReader(new StringReader(value)).readObject();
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

    private Model person() {
      var rdf = new LinkedHashModel();
      rdf.add(quad(PERSON, "https://example.org/ns#name", VF.createLiteral("Ada", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));
      rdf.add(quad(PERSON, "https://example.org/ns#address", toResource(ADDRESS), null));
      rdf.add(quad(ADDRESS, "https://example.org/ns#city", VF.createLiteral("Ghent", VF.createIRI("http://www.w3.org/2001/XMLSchema#string")), null));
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

  @Test
  void refusesWithItsOwnExceptionWhatTitaniumCannotFrame() {
    var model = new JsonLdToRdfConverter(null).toRdf4jModel("""
        {"@id": "https://e/a", "https://e/p": [{"@list": ["item"]}, "text"]}""");
    var context = JsonStructureContext.of(Json.createObjectBuilder()
        .add("p", Json.createObjectBuilder().add("@id", "https://e/p").add("@container", "@index"))
        .build());
    var converter = new RdfToJsonLdConverter(null);

    assertThrows(JsonLdException.class, () -> converter.convert(model, "https://e/a", context));
  }

  private static Statement quad(String subject, String predicate, Value object, String graph) {
    return VF.createStatement(toResource(subject), VF.createIRI(predicate), object,
        graph == null ? null : toResource(graph));
  }

  private static Resource toResource(String value) {
    return value.startsWith("_:") ? VF.createBNode(value.substring(2)) : VF.createIRI(value);
  }
}
