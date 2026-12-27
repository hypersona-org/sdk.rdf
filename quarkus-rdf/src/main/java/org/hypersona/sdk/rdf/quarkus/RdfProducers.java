package org.hypersona.sdk.rdf.quarkus;

import com.apicatalog.jsonld.loader.DocumentLoader;
import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.hypersona.sdk.rdf.jsonld.CachingDocumentLoader;
import org.hypersona.sdk.rdf.jsonld.JsonLdDocuments;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.jsonld.ResourceDocumentLoader;
import org.hypersona.sdk.rdf.jsonld.VerboseErrorDocumentLoader;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

/**
 * CDI producers for Hypersona RDF infrastructure beans.
 * Add the {@code rdf-quarkus} artifact to your Quarkus application to get
 * these beans auto-wired — no manual construction or subclassing needed.
 *
 * <p>Both converters resolve JSON-LD contexts only from the classpath documents configured in
 * {@code rdf.json-ld-contexts} (URL → classpath resource); any other context URL fails to load and nothing
 * is fetched over the network. Without that configuration no context can be loaded at all, as before.
 * {@code rdf.json-ld-native-types} sets the native-types flag of the produced {@link RdfToJsonLdConverter}.</p>
 *
 * <p>All producers are {@link DefaultBean}s: an application that needs a different document loader can produce its
 * own {@link JsonLdToRdfConverter}, {@link RdfToJsonLdConverter} or {@link RdfBodyHandler} and it replaces these.</p>
 */
@ApplicationScoped
public class RdfProducers {

    static final String CONTEXTS_KEY = RdfQuarkusConfig.PREFIX + ".json-ld-contexts";

    @Produces
    @DefaultBean
    @ApplicationScoped
    public JsonLdToRdfConverter jsonLdToRdfConverter(RdfQuarkusConfig config) {
        return new JsonLdToRdfConverter(documentLoader(config));
    }

    @Produces
    @DefaultBean
    @ApplicationScoped
    public RdfToJsonLdConverter rdfToJsonLdConverter(RdfQuarkusConfig config) {
        return new RdfToJsonLdConverter(documentLoader(config), config.jsonLdNativeTypes());
    }

    @Produces
    @DefaultBean
    @ApplicationScoped
    public RdfBodyHandler rdfBodyHandler(JsonLdToRdfConverter jsonLdConverter,
                                         RdfToJsonLdConverter rdfToJsonLdConverter) {
        return new RdfBodyHandler(jsonLdConverter, rdfToJsonLdConverter);
    }

    /**
     * Converter without context loading, as produced before configuration was supported.
     *
     * @deprecated use {@link #jsonLdToRdfConverter(RdfQuarkusConfig)}
     */
    @Deprecated(since = "3.6.0")
    public JsonLdToRdfConverter jsonLdToRdfConverter() {
        return new JsonLdToRdfConverter(null);
    }

    /**
     * Converter without context loading, as produced before configuration was supported.
     *
     * @deprecated use {@link #rdfToJsonLdConverter(RdfQuarkusConfig)}
     */
    @Deprecated(since = "3.6.0")
    public RdfToJsonLdConverter rdfToJsonLdConverter() {
        return new RdfToJsonLdConverter(null);
    }

    /**
     * Builds a classpath-only document loader from {@code rdf.json-ld-contexts}, or {@code null} (no context
     * loading) when nothing is configured. Fails fast when a configured resource is missing from the classpath or is
     * not a JSON document.
     */
    static DocumentLoader documentLoader(RdfQuarkusConfig config) {
        var contexts = config.jsonLdContexts();
        if (contexts == null || contexts.isEmpty()) {
            return null;
        }
        var classLoader = Thread.currentThread().getContextClassLoader();
        Map<URI, String> mapping = new HashMap<>();
        contexts.forEach((url, resource) -> {
            var path = resource.replaceFirst("^/+", "");
            validateContextDocument(classLoader, url, resource, path);
            mapping.put(URI.create(url), path);
        });
        return new CachingDocumentLoader(new VerboseErrorDocumentLoader(
                ResourceDocumentLoader.fromClasspath(classLoader, "", mapping)));
    }

    private static void validateContextDocument(ClassLoader classLoader, String url, String resource, String path) {
        try (var input = classLoader.getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalStateException("%s.\"%s\": classpath resource '%s' not found"
                        .formatted(CONTEXTS_KEY, url, resource));
            }
            JsonLdDocuments.read(input);
        } catch (JsonLdException | IOException e) {
            throw new IllegalStateException("%s.\"%s\": classpath resource '%s' is not a valid JSON document: %s"
                    .formatted(CONTEXTS_KEY, url, resource, e.getMessage()), e);
        }
    }
}
