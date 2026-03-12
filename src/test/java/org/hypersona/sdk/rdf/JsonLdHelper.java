package org.hypersona.sdk.rdf;

import org.hypersona.sdk.rdf.jsonld.JsonLdConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.jsonld.ResourceDocumentLoader;

public class JsonLdHelper {
    private static ResourceDocumentLoader loader = DocumentLoaderHelper.createTestInstance();
    private static JsonLdConverter jsonLdConverter = new JsonLdConverter(loader);
    private static RdfToJsonLdConverter rdfConverter = new RdfToJsonLdConverter(loader);

    JsonLdHelper() {}
    
    public static JsonLdConverter getJsonLdConverter() {
        return jsonLdConverter;
    }
    
    public static RdfToJsonLdConverter getRdfConverter() {
        return rdfConverter;
    }
    
}
