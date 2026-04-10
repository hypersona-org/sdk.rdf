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

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdErrorCode;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.DocumentLoaderOptions;

import org.hypersona.sdk.rdf.DocumentLoaderHelper;

class ResourceDocumentLoaderTest {

	private static final DocumentLoaderOptions OPTIONS = new DocumentLoaderOptions();

	@Test
	void loadsDocumentFromResources() throws JsonLdError {
		var documentLoader = DocumentLoaderHelper.createTestInstance();
		var uri = URI.create("https://www.w3.org/ns/credentials/v2");

		var doc = documentLoader.loadDocument(uri, null);

		assertNotNull(doc);
	}

	@Test
	void loadsFromFallbackIfResourceNotFound() throws JsonLdError {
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
	void reThrowsErrorsFromFallback() throws JsonLdError {
		var fallback = mock(DocumentLoader.class);
		var documentLoader = new ResourceDocumentLoader(
				"/jsonld-context",
				ResourceDocumentLoader.buildMapping("https://example.org/mapped.jsonld", "mapped.jsonld"),
				fallback);
		var uri = URI.create("https://example.org/test.jsonld");

		doThrow(new JsonLdError(JsonLdErrorCode.INVALID_BASE_IRI, "Test error")).when(fallback).loadDocument(any(), any());

		assertThrows(JsonLdError.class, () -> documentLoader.loadDocument(uri, null));
	}

	@Test
	void reThrowsInvalidFormatErrors() throws JsonLdError {
		var fallback = mock(DocumentLoader.class);
		var invalidUri = URI.create("http://test");
		var documentLoader = new ResourceDocumentLoader(
				"/jsonld-context",
				ResourceDocumentLoader.buildMapping("https://example.org/mapped.jsonld", "mapped.jsonld"),
				fallback)
				.addMapping(invalidUri, "invalid.jsonld");
		doThrow(new JsonLdError(JsonLdErrorCode.INVALID_BASE_IRI, "Test error")).when(fallback).loadDocument(any(), any());

		assertThrows(JsonLdError.class, () -> documentLoader.loadDocument(invalidUri, null));
	}

	@Test
	void fromClasspath_loadsKnownUri() throws JsonLdError {
		var loader = ResourceDocumentLoader.fromClasspath(
				ResourceDocumentLoaderTest.class.getClassLoader(),
				"/contexts",
				Map.of(URI.create("https://example.com/ctx"), "test-context.jsonld"));

		var doc = loader.loadDocument(URI.create("https://example.com/ctx"), OPTIONS);
		assertThat(doc).isNotNull();
	}

	@Test
	void fromClasspath_throwsJsonLdErrorForUnmappedUri() {
		var loader = ResourceDocumentLoader.fromClasspath(
				"/contexts",
				Map.of(URI.create("https://example.com/ctx"), "test-context.jsonld"));

		assertThatThrownBy(() ->
				loader.loadDocument(URI.create("https://unknown.example.com/other"), OPTIONS))
				.isInstanceOf(JsonLdError.class)
				.hasMessageContaining("No classpath resource mapped for URI");
	}

	@Test
	void fromClasspath_withExplicitClassLoader_loadsResource() throws JsonLdError {
		var loader = ResourceDocumentLoader.fromClasspath(
				ResourceDocumentLoaderTest.class.getClassLoader(),
				"/contexts",
				Map.of(URI.create("https://example.com/ctx"), "test-context.jsonld"));

		assertThat(loader.loadDocument(URI.create("https://example.com/ctx"), OPTIONS)).isNotNull();
	}

	@Test
	void fromClasspath_withClassLoaderThatCannotSeeResource_throwsJsonLdError() {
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
				.isInstanceOf(JsonLdError.class);
	}
}
