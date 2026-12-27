package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.URI;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.LoaderException;

import org.hypersona.sdk.rdf.DocumentLoaderHelper;

class ResourceDocumentLoaderTest {

	private static final DocumentLoader.Options OPTIONS = DocumentLoader.defaultOptions();

	@Test
	void loadsDocumentFromResources() throws LoaderException {
		var documentLoader = DocumentLoaderHelper.createTestInstance();
		var uri = URI.create("https://www.w3.org/ns/credentials/v2");

		var doc = documentLoader.loadDocument(uri, null);

		assertNotNull(doc);
	}

	@Test
	void loadsFromFallbackIfResourceNotFound() throws LoaderException {
		var fallback = mock(DocumentLoader.class);
		var documentLoader = new ResourceDocumentLoader(
				"/jsonld-context",
				ResourceDocumentLoader.buildMapping("https://example.org/mapped.jsonld", "mapped.jsonld"),
				fallback);
		var uri = URI.create("https://example.org/test.jsonld");

		documentLoader.loadDocument(uri, null);

		verify(fallback).loadDocument(uri, null);
	}

	@Test
	void reThrowsErrorsFromFallback() throws LoaderException {
		var fallback = mock(DocumentLoader.class);
		var documentLoader = new ResourceDocumentLoader(
				"/jsonld-context",
				ResourceDocumentLoader.buildMapping("https://example.org/mapped.jsonld", "mapped.jsonld"),
				fallback);
		var uri = URI.create("https://example.org/test.jsonld");

		doThrow(new LoaderException(LoaderException.ErrorCode.REMOTE, URI.create("https://example.org/test.jsonld"), "Test error")).when(fallback).loadDocument(any(), any());

		assertThrows(LoaderException.class, () -> documentLoader.loadDocument(uri, null));
	}

	@Test
	void reThrowsInvalidFormatErrors() throws LoaderException {
		var fallback = mock(DocumentLoader.class);
		var invalidUri = URI.create("http://test");
		var documentLoader = new ResourceDocumentLoader(
				"/jsonld-context",
				ResourceDocumentLoader.buildMapping("https://example.org/mapped.jsonld", "mapped.jsonld"),
				fallback)
				.addMapping(invalidUri, "invalid.jsonld");
		doThrow(new LoaderException(LoaderException.ErrorCode.REMOTE, URI.create("https://example.org/test.jsonld"), "Test error")).when(fallback).loadDocument(any(), any());

		assertThrows(LoaderException.class, () -> documentLoader.loadDocument(invalidUri, null));
	}

	@Test
	void fromClasspath_loadsKnownUri() throws LoaderException {
		var loader = ResourceDocumentLoader.fromClasspath(
				ResourceDocumentLoaderTest.class.getClassLoader(),
				"/contexts",
				Map.of(URI.create("https://example.com/ctx"), "test-context.jsonld"));

		var doc = loader.loadDocument(URI.create("https://example.com/ctx"), OPTIONS);
		assertThat(doc).isNotNull();
	}

	@Test
	void fromClasspath_throwsLoaderExceptionForUnmappedUri() {
		var loader = ResourceDocumentLoader.fromClasspath(
				"/contexts",
				Map.of(URI.create("https://example.com/ctx"), "test-context.jsonld"));

		assertThatThrownBy(() ->
				loader.loadDocument(URI.create("https://unknown.example.com/other"), OPTIONS))
				.isInstanceOf(LoaderException.class)
				.hasMessageContaining("No classpath resource mapped for URI");
	}

	@Test
	void fromClasspath_withExplicitClassLoader_loadsResource() throws LoaderException {
		var loader = ResourceDocumentLoader.fromClasspath(
				ResourceDocumentLoaderTest.class.getClassLoader(),
				"/contexts",
				Map.of(URI.create("https://example.com/ctx"), "test-context.jsonld"));

		assertThat(loader.loadDocument(URI.create("https://example.com/ctx"), OPTIONS)).isNotNull();
	}

	@Test
	void fromClasspath_withClassLoaderThatCannotSeeResource_throwsLoaderException() {
		// A ClassLoader with no parent that cannot see any resources
		var emptyLoader = new ClassLoader(null) {
			@Override
			public java.io.InputStream getResourceAsStream(String name) { return null; }
		};
		var loader = ResourceDocumentLoader.fromClasspath(
				emptyLoader,
				"/contexts",
				Map.of(URI.create("https://example.com/ctx"), "test-context.jsonld"));

		assertThatThrownBy(() ->
				loader.loadDocument(URI.create("https://example.com/ctx"), OPTIONS))
				.isInstanceOf(LoaderException.class);
	}
}
