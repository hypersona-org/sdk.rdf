package org.hypersona.sdk.rdf.jsonld;

import org.hypersona.sdk.rdf.exceptions.DisallowedContextException;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.DocumentLoaderOptions;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A higher-order document loader that restricts the allowed set of URIs by a list of given URI Patterns.
 *
 * @throws DisallowedContextException if a document URI doesn't match against any of the patterns in the whitelist
 */
public class WhitelistDocumentLoader implements DocumentLoader {
    private final DocumentLoader loader;
    private final List<Pattern> patterns;
    
    public WhitelistDocumentLoader(
            DocumentLoader loader,
            List<Pattern> patterns) {
        this.loader = loader;
        this.patterns = patterns;
    }

    @Override
    public Document loadDocument(URI url, DocumentLoaderOptions options) throws JsonLdError {
        if(!isAllowedUrl(url)) {
            throw new DisallowedContextException("Context url %s is not accepted.".formatted(url));
        }
        return loader.loadDocument(url, options);
    }
    
    private boolean isAllowedUrl(URI url) {
        return patterns.stream()
                       .map(Pattern::asPredicate)
                       .anyMatch(p -> p.test(url.toString()));
    }
    
    public static WhitelistDocumentLoader create(DocumentLoader target, String...patterns) {
        return new WhitelistDocumentLoader(target, Arrays.stream(patterns)
                                                         .map(Pattern::compile)
                                                         .toList());
    }
}
