package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.rdf.primitive.flow.QuadAcceptor;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;
import org.hypersona.sdk.rdf.DocumentLoaderHelper;
import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.JsonDocument;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class ExpandedDocumentFramerTest {

    @Test
    void frameExpandedDocument() throws IOException, JsonLdError {
        var expandedDocument = parseResource("/data/cid-expanded.jsonld");
        var frame = parseResource("/data/cid-frame.jsonld");
        var expandedFrame = parseResource("/data/cid-frame-expanded.jsonld");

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

        // TODO: improve assertions, e.g. by comparing the framed document to an expected framed document
        assertNotNull(framed);
    }

    private static JsonDocument parseResource(String path) throws IOException, JsonLdError {
        try (var is = PerformanceTest.class.getResourceAsStream(path)) {
            assertNotNull(is);
            return JsonDocument.of(is);
        }
    }
}