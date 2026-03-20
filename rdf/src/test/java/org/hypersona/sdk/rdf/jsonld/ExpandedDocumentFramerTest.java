package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.rdf.primitive.flow.QuadAcceptor;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;
import org.hypersona.sdk.rdf.DocumentLoaderHelper;
import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.JsonDocument;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpandedDocumentFramerTest {

    @Test
    void frameExpandedDocument() throws IOException, JsonLdError {
        var expandedDocument = parseResource("/data/vc-expanded.jsonld");
        var frame = parseResource("/data/vc-frame.jsonld");
        var expandedFrame = parseResource("/data/vc-frame-expanded.jsonld");

        var loader = DocumentLoaderHelper.createTestInstance();
        var expandedFrameDocument = new ExpandedDocument(frame, expandedFrame.getJsonContent()
                .orElseThrow(() -> new RuntimeException("Expanded frame has no JSON content"))
                .asJsonArray());
        var rdf = new OrderedQuadDataset();
        var c = JsonLd.toRdf(expandedDocument).loader(loader);
        c.provide(new QuadAcceptor(rdf));
        var converter = new RdfToJsonLdConverter(loader);
        var expandedInput = new ExpandedDocument(expandedDocument, converter.expanded(rdf));

        var options = new com.apicatalog.jsonld.JsonLdOptions();
        options.setDocumentLoader(loader);
        var framed = new ExpandedDocumentFramer(expandedInput, expandedFrameDocument, options)
                .frame();

        assertNotNull(framed);
        assertTrue(framed.containsKey("@context"), "Framed document should contain @context");
        assertEquals("urn:uuid:39bf3ba9-a20f-44fa-82d7-b28d07fc1d01",
                framed.getString("id"), "Framed document should contain the credential id");
        var types = framed.getJsonArray("type");
        assertNotNull(types, "Framed document should contain type");
        assertTrue(types.stream().anyMatch(v -> v.toString().contains("VerifiableCredential")),
                "Framed document should contain VerifiableCredential type");
        assertTrue(types.stream().anyMatch(v -> v.toString().contains("ExampleDegreeCredential")),
                "Framed document should contain ExampleDegreeCredential type");
        assertTrue(framed.containsKey("issuer"), "Framed document should contain issuer");
        assertTrue(framed.containsKey("credentialSubject"), "Framed document should contain credentialSubject");
        assertTrue(framed.containsKey("validFrom"), "Framed document should contain validFrom");
        assertTrue(framed.containsKey("credentialStatus"), "Framed document should contain credentialStatus");
        // proof uses full IRI key as it's not in the frame's @context
        assertTrue(framed.containsKey("https://w3id.org/security#proof"),
                "Framed document should contain proof");
    }

    private static JsonDocument parseResource(String path) throws IOException, JsonLdError {
        try (var is = PerformanceTest.class.getResourceAsStream(path)) {
            assertNotNull(is);
            return JsonDocument.of(is);
        }
    }
}