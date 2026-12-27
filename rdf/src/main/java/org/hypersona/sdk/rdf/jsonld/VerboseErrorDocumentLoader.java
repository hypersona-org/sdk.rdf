package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.HttpLoader;
import com.apicatalog.jsonld.loader.LoaderException;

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
        this(HttpLoader.create((contentType, reader) -> JsonLdDocuments.read(reader).content()));
    }

    @Override
    public Document loadDocument(URI url, Options options) throws LoaderException {
        try {
            return loader.loadDocument(url, options);
        }
        catch(LoaderException ex) {
            throw new LoaderException(ex.code(), url, "Failed to load context '%s': %s".formatted(url, ex.getMessage()), ex);
        }
    }

}
