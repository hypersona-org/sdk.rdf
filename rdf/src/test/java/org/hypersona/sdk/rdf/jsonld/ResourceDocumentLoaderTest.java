package org.hypersona.sdk.rdf.jsonld;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.URI;

import org.junit.jupiter.api.Test;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdErrorCode;
import com.apicatalog.jsonld.loader.DocumentLoader;

import org.hypersona.sdk.rdf.DocumentLoaderHelper;

class ResourceDocumentLoaderTest {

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
		var documentLoader = DocumentLoaderHelper.createTestInstance(fallback);
        var uri = URI.create("https://example.org/test.jsonld");
		
		documentLoader.loadDocument(uri, null);
		
		verify(fallback).loadDocument(uri, null);
	}
	
	@Test
	void reThrowsErrorsFromFallback() throws JsonLdError {
        var fallback = mock(DocumentLoader.class);
        var documentLoader = DocumentLoaderHelper.createTestInstance(fallback);
		var uri = URI.create("https://example.org/test.jsonld");
        
		doThrow(new JsonLdError(JsonLdErrorCode.INVALID_BASE_IRI, "Test error")).when(fallback).loadDocument(any(), any());
		
		assertThrows(JsonLdError.class, () -> documentLoader.loadDocument(uri, null));
	}
	
	@Test
	void reThrowsInvalidFormatErrors() throws JsonLdError {
        var fallback = mock(DocumentLoader.class);
        var invalidUri = URI.create("http://test");
        var documentLoader = DocumentLoaderHelper.createTestInstance(fallback)
				.addMapping(invalidUri, "invalid.jsonld");
		doThrow(new JsonLdError(JsonLdErrorCode.INVALID_BASE_IRI, "Test error")).when(fallback).loadDocument(any(), any());
		
		assertThrows(JsonLdError.class, () -> documentLoader.loadDocument(invalidUri, null));
	}
}
