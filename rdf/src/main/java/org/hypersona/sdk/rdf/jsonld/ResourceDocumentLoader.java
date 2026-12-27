package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.LoaderException;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * JSON-LD context document loader that retrieves documents from 
 * local application resources.  If the document is not found locally,
 * a fallback document loader is invoked.
 */
public class ResourceDocumentLoader implements DocumentLoader {

	private final String basePath;
	private final Map<URI, String> staticResources;
	private final DocumentLoader fallbackLoader;
	private final ClassLoader classLoader;

	ResourceDocumentLoader(String basePath, Map<URI, String> staticResources, DocumentLoader fallbackLoader) {
		this(basePath, staticResources, fallbackLoader, Thread.currentThread().getContextClassLoader());
	}

	ResourceDocumentLoader(String basePath, Map<URI, String> staticResources, DocumentLoader fallbackLoader, ClassLoader classLoader) {
		this.basePath = basePath;
		this.staticResources = staticResources;
		this.fallbackLoader = fallbackLoader;
		this.classLoader = classLoader;
	}

	/**
	 * Creates a loader that resolves URIs from classpath resources under {@code basePath}.
	 * Throws {@link LoaderException} on unmapped URIs instead of NPE.
	 * Uses {@link Thread#getContextClassLoader()} to locate resources, so resources on the
	 * calling application's classpath are found correctly.
	 *
	 * @param basePath           classpath directory prefix (e.g. {@code "contexts"})
	 * @param uriToResourceName  map of URI string to resource filename relative to basePath
	 */
	public static ResourceDocumentLoader fromClasspath(String basePath, Map<URI, String> uriToResourceName) {
		return fromClasspath(Thread.currentThread().getContextClassLoader(), basePath, uriToResourceName);
	}

	/**
	 * Creates a loader that resolves URIs from classpath resources under {@code basePath},
	 * using the given {@code classLoader} to locate resources.
	 *
	 * @param classLoader        the class loader to use for resource lookup
	 * @param basePath           classpath directory prefix (e.g. {@code "contexts"})
	 * @param uriToResourceName  map of URI string to resource filename relative to basePath
	 */
	public static ResourceDocumentLoader fromClasspath(ClassLoader classLoader, String basePath, Map<URI, String> uriToResourceName) {
      	var uriMap = new HashMap<>(uriToResourceName);
		DocumentLoader failFast = (url, opts) -> {
			throw new LoaderException(LoaderException.ErrorCode.NOT_FOUND, url,
				"No classpath resource mapped for URI: " + url);
		};
		return new ResourceDocumentLoader(basePath, uriMap, failFast, classLoader);
	}

	ResourceDocumentLoader addMapping(URI uri, String resourceFile) {
		staticResources.put(uri, resourceFile);
		return this;
	}

    
    public static Map<URI, String> buildMapping(String... args) {
        return IntStream.iterate(0, i -> i < args.length, i -> i + 2)
                        .collect(HashMap::new, 
                                 (m, i) -> m.put(URI.create(args[i]), args[i+1]), 
                                 HashMap::putAll);
    }
	
	@Override
	public Document loadDocument(URI url, Options options) throws LoaderException {
		var filename = staticResources.get(url);
		var document = filename == null ? null : loadResource(url, filename);
		return document == null ? fallbackLoader.loadDocument(url, options) : document;
	}

	private Document loadResource(URI url, String filename) throws LoaderException {
		var path = String.join("/", basePath, filename);
		// ClassLoader.getResourceAsStream does not accept a leading slash
		var resourceName = path.startsWith("/") ? path.substring(1) : path;
		try (var resource = classLoader.getResourceAsStream(resourceName)) {
			return resource == null ? null : JsonLdDocuments.read(resource);
		} catch (IOException | JsonLdException e) {
			throw new LoaderException(url, "Classpath resource '%s' is not readable".formatted(resourceName), e);
		}
	}
}
