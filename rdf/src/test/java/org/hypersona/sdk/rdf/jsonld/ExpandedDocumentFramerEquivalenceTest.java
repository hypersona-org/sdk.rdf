package org.hypersona.sdk.rdf.jsonld;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdOptions;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.processor.ExpansionProcessor;
import java.io.StringReader;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * {@link ExpandedDocumentFramer} skips the expansion step of Titanium's framing, so on documents that need no remote
 * context it must give exactly what {@code JsonLd.frame} gives, for each branch of the result shaping (steps 14 to 21).
 */
class ExpandedDocumentFramerEquivalenceTest {

    private static final String INPUT = """
            {
              "@context": {"@vocab": "urn:ex:"},
              "@graph": [
                {"@id": "urn:a", "@type": "Person", "name": "Ann", "knows": {"@id": "urn:b"}},
                {"@id": "urn:b", "@type": "Person", "name": "Bob"},
                {"@id": "urn:c", "@type": "Place", "name": "Ghent"}
              ]
            }
            """;

    static Stream<Arguments> frames() {
        return Stream.of(
                // One match, merged graph: a single object, no @graph (omitGraph defaults to true in 1.1)
                Arguments.of("one match", """
                        {"@context": {"@vocab": "urn:ex:"}, "@type": "Place"}
                        """, null),
                // Several matches: the array becomes the value of @graph
                Arguments.of("several matches", """
                        {"@context": {"@vocab": "urn:ex:"}, "@type": "Person"}
                        """, null),
                // No match: an empty array becomes an empty object
                Arguments.of("no match", """
                        {"@context": {"@vocab": "urn:ex:"}, "@type": "Nothing"}
                        """, null),
                // A frame that names @graph frames the default graph
                Arguments.of("frame names @graph", """
                        {"@context": {"@vocab": "urn:ex:"}, "@graph": {"@type": "Place"}}
                        """, null),
                // omitGraph false: a single result goes inside @graph
                Arguments.of("omitGraph false, one match", """
                        {"@context": {"@vocab": "urn:ex:"}, "@type": "Place"}
                        """, false),
                // omitGraph false and no match: an empty @graph
                Arguments.of("omitGraph false, no match", """
                        {"@context": {"@vocab": "urn:ex:"}, "@type": "Nothing"}
                        """, false),
                // omitGraph true with several matches still keeps @graph
                Arguments.of("omitGraph true, several matches", """
                        {"@context": {"@vocab": "urn:ex:"}, "@type": "Person"}
                        """, true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("frames")
    void framesAsTitaniumDoes(String name, String frame, Boolean omitGraph) throws JsonLdError {
        JsonLdOptions options = new JsonLdOptions();
        options.setOmitGraph(omitGraph);

        var expected = JsonLd.frame(document(INPUT), document(frame)).options(options).get();

        var input = new ExpandedDocument(document(INPUT), JsonLd.expand(document(INPUT)).options(options).get());
        var expandedFrame = new ExpandedDocument(document(frame),
                ExpansionProcessor.expand(document(frame), options, true));
        var framed = new ExpandedDocumentFramer(input, expandedFrame, options).frame();

        assertEquals(expected, framed);
    }

    private static JsonDocument document(String json) throws JsonLdError {
        return JsonDocument.of(new StringReader(json));
    }
}
