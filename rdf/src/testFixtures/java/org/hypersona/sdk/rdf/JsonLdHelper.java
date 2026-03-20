package org.hypersona.sdk.rdf;

import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.jsonld.ResourceDocumentLoader;

public class JsonLdHelper {
    private static ResourceDocumentLoader loader = DocumentLoaderHelper.createTestInstance();
    private static JsonLdToRdfConverter jsonLdConverter = new JsonLdToRdfConverter(loader);
    private static RdfToJsonLdConverter rdfConverter = new RdfToJsonLdConverter(loader);

    JsonLdHelper() {}

    public static JsonLdToRdfConverter getJsonLdToRdfConverter() {
        return jsonLdConverter;
    }

    public static RdfToJsonLdConverter getRdfConverter() {
        return rdfConverter;
    }

}
