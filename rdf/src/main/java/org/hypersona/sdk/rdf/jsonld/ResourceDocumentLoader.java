package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.DocumentLoaderOptions;

import java.io.Serial;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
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
	 * Throws {@link com.apicatalog.jsonld.JsonLdError} on unmapped URIs instead of NPE.
	 * Uses {@link Thread#getContextClassLoader()} to locate resources, so resources on the
	 * calling application's classpath are found correctly.
	 *
	 * @param basePath           classpath directory prefix (e.g. {@code "contexts"})
	 * @param uriToResourceName  map of URI string to resource filename relative to basePath
	 */
	public static ResourceDocumentLoader fromClasspath(String basePath, Map<String, String> uriToResourceName) {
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
	public static ResourceDocumentLoader fromClasspath(ClassLoader classLoader, String basePath, Map<String, String> uriToResourceName) {
		var uriMap = new HashMap<URI, String>();
		uriToResourceName.forEach((uriStr, resource) -> uriMap.put(URI.create(uriStr), resource));
		DocumentLoader failFast = (url, opts) -> {
			throw new JsonLdError(
				com.apicatalog.jsonld.JsonLdErrorCode.LOADING_DOCUMENT_FAILED,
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
	public Document loadDocument(URI url, DocumentLoaderOptions options) throws JsonLdError {
		try {
			return Optional.of(staticResources)
					.map(r -> r.get(url))
					.flatMap(this::loadResource)
					.orElseGet(wrapSupplierErrors(() ->  fallbackLoader.loadDocument(url, options)));
		}
		catch(JsonLdWrappingException wrapper) {
			// Unwrap JsonLD errors
			throw (JsonLdError)wrapper.getCause();
		}
	}

	private Optional<Document> loadResource(String filename) {
		var path = String.join("/", basePath, filename);
		// ClassLoader.getResourceAsStream does not accept a leading slash
		var resourceName = path.startsWith("/") ? path.substring(1) : path;
		return Optional.ofNullable(classLoader.getResourceAsStream(resourceName))
				.map(wrapFunctionErrors(JsonDocument::of));
	}
	
	/**
	 * Holds a JsonLdException, but is a runtime exception.  This to be able
	 * to use Java optional, but still being able to keep the checked exceptions
	 * that are being thrown.
	 */
	private class JsonLdWrappingException extends RuntimeException {
		@Serial
		private static final long serialVersionUID = 1L;
		
		public JsonLdWrappingException(JsonLdError cause) {
			super(cause);
		}
	}

	@FunctionalInterface
	private interface ThrowingSupplier<O> {
		O get() throws JsonLdError;
	}
	
	private <O> Supplier<O> wrapSupplierErrors(ThrowingSupplier<O> t) {
		return () -> {
			try {
				return t.get();
			}
			catch(JsonLdError ex) {
				throw new JsonLdWrappingException(ex);
			}
		};
	}

	@FunctionalInterface
	private interface ThrowingFunction<I, O> {
		O apply(I arg) throws JsonLdError;
	}
	
	private <I, O> Function<I, O> wrapFunctionErrors(ThrowingFunction<I, O> t) {
		return in -> {
			try {
				return t.apply(in);
			}
			catch(JsonLdError ex) {
				throw new JsonLdWrappingException(ex);
			}
		};
	}
}
