package org.hypersona.sdk.rdf.jsonld;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.StringReader;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.apicatalog.rdf.Rdf;
import com.apicatalog.rdf.RdfNQuad;
import com.apicatalog.rdf.RdfValue;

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
            var rdf = Rdf.createDataset();
            rdf.add(quad("https://credential.status/123/revocation/456", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Rdf.createResource("https://w3id.org/vc-revocation-list-2020#RevocationList2020Status"), null));
            rdf.add(quad("https://credential.status/123/revocation/456", "https://w3id.org/vc-revocation-list-2020#revocationListCredential", Rdf.createResource("https://revocation.list/123"), null));
            rdf.add(quad("https://credential.status/123/revocation/456", "https://w3id.org/vc-revocation-list-2020#revocationListIndex", Rdf.createValue("20"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Rdf.createResource("https://www.w3.org/2018/credentials#VerifiableCredential"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://w3id.org/security#proof", Rdf.createResource("_:b0"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#credentialStatus", Rdf.createResource("https://credential.status/123/revocation/456"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#issuanceDate", Rdf.createTypedString("2022-08-24T08:20:12.935Z", "http://www.w3.org/2001/XMLSchema#dateTime"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#issuer", Rdf.createResource("https://web.id/123"), null));
            rdf.add(quad("_:b1", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Rdf.createResource("https://w3id.org/security#Ed25519Signature2020"), "_:b0"));
            rdf.add(quad("_:b1", "http://purl.org/dc/terms/created", Rdf.createTypedString("2022-08-24T08:20:13.38144166Z", "http://www.w3.org/2001/XMLSchema#dateTime"), "_:b0"));
            rdf.add(quad("_:b1", "https://w3id.org/security#proofPurpose", Rdf.createResource("https://w3id.org/security#assertionMethod"), "_:b0"));
            rdf.add(quad("_:b1", "https://w3id.org/security#proofValue", Rdf.createTypedString("zWaWtLJVA27LjHPcMspGUaiYAg1Jhom6LYrQV1R139yb2wY3Yj9nrtQavNQmfAMUBradyVVfeF3BiYYdKVtAmDP6", "https://w3id.org/security#multibase"), "_:b0"));
            rdf.add(quad("_:b1", "https://w3id.org/security#verificationMethod", Rdf.createResource("https://verification.method/123"), "_:b0"));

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
            
            assertThat(expected, is(equalTo(result)));
        }
        
        @Test
        void convertsRdfWithOnlyDefaultGraph() {
            var rdf = Rdf.createDataset();
            rdf.add(quad("https://credential.status/123/revocation/456", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Rdf.createResource("https://w3id.org/vc-revocation-list-2020#RevocationList2020Status"), null));
            rdf.add(quad("https://credential.status/123/revocation/456", "https://w3id.org/vc-revocation-list-2020#revocationListCredential", Rdf.createResource("https://revocation.list/123"), null));
            rdf.add(quad("https://credential.status/123/revocation/456", "https://w3id.org/vc-revocation-list-2020#revocationListIndex", Rdf.createValue("20"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", Rdf.createResource("https://www.w3.org/2018/credentials#VerifiableCredential"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#credentialStatus", Rdf.createResource("https://credential.status/123/revocation/456"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#issuanceDate", Rdf.createTypedString("2022-08-24T08:20:12.935Z", "http://www.w3.org/2001/XMLSchema#dateTime"), null));
            rdf.add(quad("urn:uuid:d6abaec5-5c0c-4553-b271-130e60c76ed9", "https://www.w3.org/2018/credentials#issuer", Rdf.createResource("https://web.id/123"), null));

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
            
            assertThat(expected, is(equalTo(result)));
        }
        
    }
    
    @Nested
    class Expanded {
    	
    	@Test
    	void generatesExpandedJsonLd() {
            var rdf = Rdf.createDataset();
            rdf.add(quad("https://example.org/person/1", "http://www.schema.org/name", Rdf.createString("test person"), null));
            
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
    
    private static RdfNQuad quad(String subject, String predicate, RdfValue object, String graph) {
        return Rdf.createNQuad(Rdf.createResource(subject), 
                               Rdf.createResource(predicate), 
                               object, 
                               graph == null ? null : Rdf.createResource(graph));
    }
}
