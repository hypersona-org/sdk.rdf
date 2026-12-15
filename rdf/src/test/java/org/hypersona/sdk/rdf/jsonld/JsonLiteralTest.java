package org.hypersona.sdk.rdf.jsonld;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import java.io.StringReader;
import java.util.List;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter.JsonStructureContext;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.junit.jupiter.api.Test;

/**
 * JSON literals ({@code rdf:JSON}, JSON-LD 1.1 {@code "@type": "@json"}): a term typed {@code @json} frames an
 * {@code rdf:JSON} literal as the JSON it holds, and reading that JSON back gives the same literal.
 */
class JsonLiteralTest {

    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();
    private static final IRI SUBJECT = VF.createIRI("https://example.org/key");
    private static final IRI JWK = VF.createIRI("https://example.org/ns#publicKeyJwk");
    private static final JsonObject CONTEXT = Json.createObjectBuilder()
            .add("publicKeyJwk", Json.createObjectBuilder().add("@id", JWK.stringValue()).add("@type", "@json"))
            .build();

    @Test
    void aJsonTermFramesTheLiteralAsJson() {
        Model model = new LinkedHashModel();
        model.add(SUBJECT, RDF.TYPE, VF.createIRI("https://example.org/ns#Key"));
        model.add(SUBJECT, JWK, VF.createLiteral("{\"crv\":\"Ed25519\",\"kty\":\"OKP\",\"x\":\"abc\"}", RDF.JSON));

        for (boolean nativeTypes : List.of(true, false)) {
            var framed = new RdfToJsonLdConverter(null, nativeTypes)
                    .convert(new RdfProxy(model, SUBJECT), JsonStructureContext.of(CONTEXT)).asJsonObject();

            JsonValue jwk = framed.get("publicKeyJwk");
            assertEquals(JsonValue.ValueType.OBJECT, jwk == null ? null : jwk.getValueType(), nativeTypes + " " + framed);
            assertEquals("OKP", jwk.asJsonObject().getString("kty"));
        }
    }

    @Test
    void framedJsonReadsBackAsTheSameLiteral() {
        Model model = new LinkedHashModel();
        model.add(SUBJECT, JWK, VF.createLiteral("{\"crv\":\"Ed25519\",\"kty\":\"OKP\",\"x\":\"abc\"}", RDF.JSON));
        var framed = new RdfToJsonLdConverter(null, true)
                .convert(new RdfProxy(model, SUBJECT), JsonStructureContext.of(CONTEXT)).asJsonObject();

        Model read = new JsonLdToRdfConverter(null).toRdf4jModel(framed.toString());
        Literal literal = (Literal) read.filter(SUBJECT, JWK, null).objects().iterator().next();
        assertEquals(RDF.JSON, literal.getDatatype());
        assertEquals("abc", Json.createReader(new StringReader(literal.getLabel())).readObject().getString("x"));
    }

    @Rdf
    interface Key {
        @Predicate(value = "https://example.org/ns#publicKeyJwk", datatype = "http://www.w3.org/1999/02/22-rdf-syntax-ns#JSON")
        String publicKeyJwk();

        @Predicate(value = "https://example.org/ns#publicKeyJwk", datatype = "http://www.w3.org/1999/02/22-rdf-syntax-ns#JSON")
        void setPublicKeyJwk(String publicKeyJwk);
    }

    @Test
    void aProxyWritesJsonTextAsAJsonLiteralAndReadsItBack() {
        Key key = RdfProxy.create(Key.class, SUBJECT.stringValue());
        key.setPublicKeyJwk("{\"kty\":\"OKP\",\"x\":\"abc\"}");

        RdfProxy proxy = RdfProxy.fromProxy(key).orElseThrow();
        Literal literal = (Literal) proxy.getModel().filter(SUBJECT, JWK, null).objects().iterator().next();
        assertEquals(RDF.JSON, literal.getDatatype());
        assertEquals("{\"kty\":\"OKP\",\"x\":\"abc\"}", key.publicKeyJwk());

        var framed = new RdfToJsonLdConverter(null, true).convert(proxy, JsonStructureContext.of(CONTEXT))
                .asJsonObject();
        assertEquals("abc", framed.getJsonObject("publicKeyJwk").getString("x"), framed.toString());
    }
}
