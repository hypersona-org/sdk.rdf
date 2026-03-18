package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.DocumentLoaderOptions;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;

import java.net.URI;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * A higher-order document loader that keeps already-loaded documents in cache.
 */
public class CachingDocumentLoader implements DocumentLoader {
    // ignore options for now, we don't use them
    private final LoadingCache<URI, Document> cache =
        CacheBuilder.newBuilder()
                    .maximumSize(100)
                    .expireAfterWrite(1, TimeUnit.HOURS)
                    .build(cacheLoader());
    
    private final DocumentLoader target;
    
    public CachingDocumentLoader(
            DocumentLoader target) {
        this.target = target;
    }

    @Override
    public Document loadDocument(URI url, DocumentLoaderOptions options) throws JsonLdError {
        try {
            return cache.get(url);
        } catch (ExecutionException e) {
            Thread.interrupted();
            if(e.getCause() instanceof JsonLdError jsonLdError) {
                throw jsonLdError;
            }
            return null;
        }
    }
    
    private CacheLoader<URI, Document> cacheLoader() {
        return new CacheLoader<>() {

            @Override
            public Document load(URI url) throws Exception {
                return target.loadDocument(url, new DocumentLoaderOptions());
            }
            
        };
    }
    
    
}
