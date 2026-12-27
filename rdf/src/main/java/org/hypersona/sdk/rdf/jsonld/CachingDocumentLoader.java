package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.LoaderException;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.CacheLoader.InvalidCacheLoadException;
import com.google.common.cache.LoadingCache;
import com.google.common.util.concurrent.UncheckedExecutionException;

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
    public Document loadDocument(URI url, Options options) throws LoaderException {
        try {
            return cache.get(url);
        } catch (ExecutionException | UncheckedExecutionException e) {
            if(e.getCause() instanceof LoaderException loaderException) {
                throw loaderException;
            }
            throw loadingFailed(url, e.getCause());
        } catch (InvalidCacheLoadException e) {
            // the target loader returned null
            throw loadingFailed(url, e);
        }
    }

    private static LoaderException loadingFailed(URI url, Throwable cause) {
        return new LoaderException(url, "Failed to load document %s: %s".formatted(url, cause), cause);
    }
    
    private CacheLoader<URI, Document> cacheLoader() {
        return new CacheLoader<>() {

            @Override
            public Document load(URI url) throws Exception {
                return target.loadDocument(url, DocumentLoader.defaultOptions());
            }
            
        };
    }
    
    
}
