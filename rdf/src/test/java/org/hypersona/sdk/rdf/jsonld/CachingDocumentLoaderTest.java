package org.hypersona.sdk.rdf.jsonld;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdErrorCode;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;

@ExtendWith(MockitoExtension.class)
class CachingDocumentLoaderTest {
    @Mock private DocumentLoader target;
    
    @InjectMocks
    private CachingDocumentLoader loader;
    
    @Nested
    class LoadDocument {
        
        @Test
        void valueFromTarget() throws JsonLdError {
            var uri = URI.create("uri");
            var doc = mock(Document.class);
            when(target.loadDocument(eq(uri), any())).thenReturn(doc);

            var result = loader.loadDocument(uri, null);
            
            assertThat(result, is(equalTo(doc)));
        }
        
        @Test
        void cachesResult() throws JsonLdError {
            var uri = URI.create("uri");
            var doc = mock(Document.class);
            when(target.loadDocument(eq(uri), any())).thenReturn(doc);

            loader.loadDocument(uri, null);
            loader.loadDocument(uri, null);
            loader.loadDocument(uri, null);
            
            verify(target, times(1)).loadDocument(eq(uri), any());
        }
        
        @Test
        void rethrowsJsonLdError() throws JsonLdError {
            var uri = URI.create("uri");
            var error = new JsonLdError(JsonLdErrorCode.COLLIDING_KEYWORDS);
            when(target.loadDocument(any(), any())).thenThrow(error);
            
            var result = assertThrows(JsonLdError.class, 
                                      () -> loader.loadDocument(uri, null));
            assertThat(result, is(equalTo(error)));
        }

        @Test
        void shouldFailWithLoadingDocumentFailedWhenTargetThrowsCheckedException() throws JsonLdError {
            // given
            var uri = URI.create("uri");
            var cause = new java.io.IOException("disk on fire");
            when(target.loadDocument(any(), any())).thenAnswer(invocation -> { throw cause; });

            // when / then
            var result = assertThrows(JsonLdError.class, () -> loader.loadDocument(uri, null));
            assertThat(result.getCode(), is(JsonLdErrorCode.LOADING_DOCUMENT_FAILED));
            assertThat(result.getCause(), is(cause));
            assertThat(result.getMessage().contains("uri"), is(true));
        }

        @Test
        void shouldFailWithLoadingDocumentFailedWhenTargetThrowsRuntimeException() throws JsonLdError {
            // given
            var uri = URI.create("uri");
            var cause = new IllegalStateException("boom");
            when(target.loadDocument(any(), any())).thenThrow(cause);

            // when / then
            var result = assertThrows(JsonLdError.class, () -> loader.loadDocument(uri, null));
            assertThat(result.getCode(), is(JsonLdErrorCode.LOADING_DOCUMENT_FAILED));
            assertThat(result.getCause(), is(cause));
        }

        @Test
        void shouldFailWithLoadingDocumentFailedWhenTargetReturnsNull() throws JsonLdError {
            // given
            var uri = URI.create("uri");
            when(target.loadDocument(any(), any())).thenReturn(null);

            // when / then
            var result = assertThrows(JsonLdError.class, () -> loader.loadDocument(uri, null));
            assertThat(result.getCode(), is(JsonLdErrorCode.LOADING_DOCUMENT_FAILED));
        }
        
    }
}
