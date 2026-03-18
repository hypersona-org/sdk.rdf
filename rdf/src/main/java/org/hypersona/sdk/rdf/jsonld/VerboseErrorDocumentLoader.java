package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.DocumentLoaderOptions;
import com.apicatalog.jsonld.loader.HttpLoader;

import java.net.URI;

/**
 * A higher-order document loader that throws a verbose error if something goes wrong.
 */
public class VerboseErrorDocumentLoader implements DocumentLoader {
    private final DocumentLoader loader;
    
    public VerboseErrorDocumentLoader(
            DocumentLoader loader) {
        this.loader = loader;
    }
    
    public VerboseErrorDocumentLoader() {
        this(HttpLoader.defaultInstance());
    }

    @Override
    public Document loadDocument(URI url, DocumentLoaderOptions options) throws JsonLdError {
        try {
            return loader.loadDocument(url, options);
        }
        catch(JsonLdError ex) {
            throw new JsonLdError(ex.getCode(), "Failed to load context '%s': %s".formatted(url, ex.getMessage()));
        }
    }

}
