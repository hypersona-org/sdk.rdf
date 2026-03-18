package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VerboseErrorDocumentLoaderTest {
    @Mock private DocumentLoader target;
    
    @InjectMocks
    private VerboseErrorDocumentLoader loader;
    
    @Nested
    class LoadDocument {
        
        @Test
        void usingTarget() throws JsonLdError {
            var uri = URI.create("http://uri");
            var doc = mock(Document.class);
            when(target.loadDocument(uri, null)).thenReturn(doc);
            
            var result = loader.loadDocument(uri, null);
            
            assertThat(result, is(equalTo(doc)));
        }
        
    }
}
