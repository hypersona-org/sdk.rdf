package org.hypersona.sdk.rdf.jsonld;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.apicatalog.rdf.model.RdfQuad;
import com.apicatalog.rdf.model.RdfTerm;
import com.apicatalog.rdf.primitive.Literal;
import com.apicatalog.rdf.primitive.Quad;
import com.apicatalog.rdf.primitive.Resource;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;
import java.io.StringReader;

import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.hypersona.sdk.rdf.ModelWithId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter.JsonStructureContext;
import jakarta.json.Json;
import lombok.extern.slf4j.Slf4j;

@Slf4j
class RdfToJsonLdConverterTest {
    private RdfToJsonLdConverter converter = JsonLdHelper.getRdfConverter();
    
    @Nested
    class Convert {
        
        @Test
        void convertsRdfToJson() {
            var rdf = new OrderedQuadDataset();
            rdf.add(quad("https://credential.status/123/revocation/456", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Resource.createIRI("https://w3id.org/vc-revocation-list-2020#RevocationList2020Status"), null));
            rdf.add(quad("https://credential.status/123/revocation/456", "https://w3id.org/vc-revocation-list-2020#revocationListCredential", Resource.createIRI("https://revocation.list/123"), null));
            rdf.add(quad("https://credential.status/123/revocation/456", "https://w3id.org/vc-revocation-list-2020#revocationListIndex", Literal.of("20", "http://www.w3.org/2001/XMLSchema#string"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Resource.createIRI("https://www.w3.org/2018/credentials#VerifiableCredential"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://w3id.org/security#proof", Resource.createBlankNode("_:b0"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#credentialStatus", Resource.createIRI("https://credential.status/123/revocation/456"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#issuanceDate",
                Literal.of("2022-08-24T08:20:12.935Z", "http://www.w3.org/2001/XMLSchema#dateTime"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#issuer", Resource.createIRI("https://web.id/123"), null));
            rdf.add(quad("_:b1", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Resource.createIRI("https://w3id.org/security#Ed25519Signature2020"), "_:b0"));
            rdf.add(quad("_:b1", "http://purl.org/dc/terms/created", Literal.of("2022-08-24T08:20:13.38144166Z", "http://www.w3.org/2001/XMLSchema#dateTime"), "_:b0"));
            rdf.add(quad("_:b1", "https://w3id.org/security#proofPurpose", Resource.createIRI("https://w3id.org/security#assertionMethod"), "_:b0"));
            rdf.add(quad("_:b1", "https://w3id.org/security#proofValue", Literal.of("zWaWtLJVA27LjHPcMspGUaiYAg1Jhom6LYrQV1R139yb2wY3Yj9nrtQavNQmfAMUBradyVVfeF3BiYYdKVtAmDP6", "https://w3id.org/security#multibase"), "_:b0"));
            rdf.add(quad("_:b1", "https://w3id.org/security#verificationMethod", Resource.createIRI("https://verification.method/123"), "_:b0"));

            var context = JsonStructureContext.of(Json.createArrayBuilder()
                                                      .add("https://www.w3.org/2018/credentials/v1")
                                                      .add("https://w3id.org/vc-revocation-list-2020/v1")
                                                      .add("https://w3id.org/security/suites/ed25519-2020/v1")
                                                      .build());
            
            var result = converter.convert(rdf, "urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", context);
            
            var expected = Json.createReader(new StringReader("""
					{
					    "id": "urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9",
					    "type": "VerifiableCredential",
					    "proof": {
					        "type": "Ed25519Signature2020",
					        "created": "2022-08-24T08:20:13.38144166Z",
					        "proofPurpose": "assertionMethod",
					        "proofValue": "zWaWtLJVA27LjHPcMspGUaiYAg1Jhom6LYrQV1R139yb2wY3Yj9nrtQavNQmfAMUBradyVVfeF3BiYYdKVtAmDP6",
					        "verificationMethod": "https://verification.method/123"
					    },
					    "credentialStatus": {
					        "id": "https://credential.status/123/revocation/456",
					        "type": "RevocationList2020Status",
					        "revocationListCredential": "https://revocation.list/123",
					        "revocationListIndex": "20"
					    },
					    "issuanceDate": "2022-08-24T08:20:12.935Z",
					    "issuer": "https://web.id/123",
					    "@context": [
					        "https://www.w3.org/2018/credentials/v1",
					        "https://w3id.org/vc-revocation-list-2020/v1",
					        "https://w3id.org/security/suites/ed25519-2020/v1"
					    ]
					}                    
                    """)).read();
            
            assertThat(result, is(equalTo(expected)));
        }
        
        @Test
        void convertsRdfWithOnlyDefaultGraph() {
            var rdf = new OrderedQuadDataset();
            rdf.add(quad("https://credential.status/123/revocation/456", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Resource.createIRI("https://w3id.org/vc-revocation-list-2020#RevocationList2020Status"), null));
            rdf.add(quad("https://credential.status/123/revocation/456", "https://w3id.org/vc-revocation-list-2020#revocationListCredential", Resource.createIRI("https://revocation.list/123"), null));
            rdf.add(quad("https://credential.status/123/revocation/456", "https://w3id.org/vc-revocation-list-2020#revocationListIndex", Literal.of("20", "http://www.w3.org/2001/XMLSchema#string"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Resource.createIRI("https://www.w3.org/2018/credentials#VerifiableCredential"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#credentialStatus", Resource.createIRI("https://credential.status/123/revocation/456"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#issuanceDate", Literal.of("2022-08-24T08:20:12.935Z", "http://www.w3.org/2001/XMLSchema#dateTime"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#issuer", Resource.createIRI("https://web.id/123"), null));

            var context = JsonStructureContext.of(Json.createArrayBuilder()
                                                      .add("https://www.w3.org/2018/credentials/v1")
                                                      .add("https://w3id.org/vc-revocation-list-2020/v1")
                                                      .add("https://w3id.org/security/suites/ed25519-2020/v1")
                                                      .build());
            
            var result = converter.convert(rdf, "urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", context);
            
            var expected = Json.createReader(new StringReader("""
                    {
                        "id": "urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9",
                        "type": "VerifiableCredential",
                        "credentialStatus": {
                            "id": "https://credential.status/123/revocation/456",
                            "type": "RevocationList2020Status",
                            "revocationListCredential": "https://revocation.list/123",
                            "revocationListIndex": "20"
                        },
                        "issuanceDate": "2022-08-24T08:20:12.935Z",
                        "issuer": "https://web.id/123",
                        "@context": [
                            "https://www.w3.org/2018/credentials/v1",
                            "https://w3id.org/vc-revocation-list-2020/v1",
                            "https://w3id.org/security/suites/ed25519-2020/v1"
                        ]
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
            var idResource = vf.createIRI("https://example.org/credential/1");
            ModelWithId modelWithId = new ModelWithId() {
                @Override public org.eclipse.rdf4j.model.Model getModel() { return model; }
                @Override public org.eclipse.rdf4j.model.Resource getIdResource() { return idResource; }
            };
            var context = JsonStructureContext.of(
                    Json.createArrayBuilder()
                            .add("https://www.w3.org/2018/credentials/v1")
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
                    .addContext("https://www.w3.org/2018/credentials/v1")
                    .build();

            assertNotNull(ctx);
            assertNotNull(ctx.asJson());
        }

        @Test
        void buildsContextFromMultipleUris() {
            var ctx = converter.contextBuilder()
                    .addContext("https://www.w3.org/2018/credentials/v1")
                    .addContext("https://w3id.org/vc-revocation-list-2020/v1")
                    .build();

            assertNotNull(ctx);
            assertNotNull(ctx.asJson());
        }

        @Test
        void buildsContextFromJavaUri() {
            var ctx = converter.contextBuilder()
                    .addContext(java.net.URI.create("https://www.w3.org/2018/credentials/v1"))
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
            rdf.add(quad("https://example.org/person/1", "http://www.schema.org/name", Literal.of("test person", "http://www.w3.org/2001/XMLSchema#string"), null));
            
            var result = converter.expanded(rdf);
            
            log.info("Result: {}", result);
            assertNotNull(result);
            assertThat(result, hasSize(1));
            var obj = result.get(0).asJsonObject();
            assertThat(obj.getString("@id"), is(equalTo("https://example.org/person/1")));
            var val = obj.getJsonArray("http://www.schema.org/name");
            assertThat(val, hasSize(1));
            assertThat(val.get(0).asJsonObject().getString("@value"), is(equalTo("test person")));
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
