package org.hypersona.sdk.rdf.jsonld;

import org.hypersona.sdk.rdf.exceptions.DisallowedContextException;
import com.apicatalog.jsonld.Document;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.LoaderException;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.util.stream.IntStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Slf4j
class WhitelistDocumentLoaderTest {
    @Mock private DocumentLoader target;
    
    private WhitelistDocumentLoader createLoader(String... patterns) {
        return WhitelistDocumentLoader.create(target, patterns);
    }
    
    @Nested
    class LoadDocument {
        
        @Test
        void isValueFromLoader_whenUrlMatchesAPattern() throws LoaderException {
            var doc = new Document(null, java.util.Map.of(), null, null, null);
            when(target.loadDocument(any(), any())).thenReturn(doc);
            
            var loader = createLoader("https://solid.url/.*",
                                      "https://other-solid.url/.*");
            
            var result = loader.loadDocument(URI.create("https://solid.url/context.json"), null);
            
            assertThat(result, is(equalTo(doc)));
        }
        
        @Test
        void throwsException_whenUrlDoesntMatchAnyPattern() {
            var loader = createLoader("https://solid.url/.*",
                                      "https://other-solid.url/.*");
            var wrongUri = URI.create("https://wrong-solid.url/context.json");

            assertThrows(DisallowedContextException.class, 
                         () -> loader.loadDocument(wrongUri, null));
        }
        
    }
 
    @Nested
    class Benchmark {
    	
    	@Test
    	void checkPerformance() throws Exception {
            var doc = new Document(null, java.util.Map.of(), null, null, null);
            when(target.loadDocument(any(), any())).thenReturn(doc);
            var iterations = 1000;
            var nPatterns = 100;
            var patterns = IntStream.range(0, nPatterns)
            		.mapToObj("https://host-%d/"::formatted)
            		.toList();

            var loader = createLoader(patterns.toArray(new String[0]));

            var start = System.currentTimeMillis();
            for (int i = 0; i < iterations; i++) {
            	loader.loadDocument(URI.create("https://host-%d/context.json".formatted(nPatterns / 2)), null);
            }
            var elapsed = System.currentTimeMillis() - start;
            log.info("Ran {} iterations for {} patterns in {} msecs", iterations, nPatterns, elapsed);
    	}
    }
}
