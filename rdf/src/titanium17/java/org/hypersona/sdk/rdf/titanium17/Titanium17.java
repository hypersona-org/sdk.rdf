package org.hypersona.sdk.rdf.titanium17;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdErrorCode;
import com.apicatalog.jsonld.JsonLdOptions;
import com.apicatalog.jsonld.JsonLdVersion;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.serialization.QuadsToJsonld;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.processor.ToRdfProcessor;
import com.apicatalog.rdf.api.RdfConsumerException;
import com.apicatalog.rdf.api.RdfQuadConsumer;

import java.io.StringReader;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * What the SDK did up to 4.9.0, on Titanium JSON-LD 1.7.0. Documents people stored were read and written by it, so the
 * tests hold the SDK of today against it. It runs in a class loader of its own, as Titanium 1.7 and 2 share their
 * package names: every parameter and every answer is a type of the JDK.
 *
 * <p>A quad is the list of its subject, predicate, object, datatype, language, direction and graph. A failure is the name
 * of its error code.
 */
public final class Titanium17 {

    private static final String RDF_LANG_STRING = "http://www.w3.org/1999/02/22-rdf-syntax-ns#langString";

    private Titanium17() {}

    /** The quads of a document, or the error code. */
    public static Object toRdf(String json, Map<String, String> documents, Map<String, String> options) {
        List<List<String>> quads = new ArrayList<>();
        RdfQuadConsumer consumer = (subject, predicate, object, datatype, language, direction, graph) -> {
            // Titanium 1.7 typed a language-tagged string as xsd:string. The SDK kept the language, so it was a langString.
            quads.add(Arrays.asList(subject, predicate, object, language == null ? datatype : RDF_LANG_STRING, language,
                    direction, graph));
            return null;
        };
        try {
            var document = document(json);
            if (options.containsKey("documentUrl")) {
                document.setDocumentUrl(URI.create(options.get("documentUrl")));
            }
            ToRdfProcessor.toRdf(consumer, document, options(documents, options));
            return quads;
        } catch (JsonLdError e) {
            return e.getCode().name();
        }
    }

    /** The expanded document of the quads. */
    public static String fromRdf(List<List<String>> quads, boolean useNativeTypes) throws JsonLdError {
        var converter = new JsonLd11QuadsToJsonld().useNativeTypes(useNativeTypes);
        try {
            for (var quad : quads) {
                converter.quad(quad.get(0), quad.get(1), quad.get(2), quad.get(3), quad.get(4), quad.get(5), quad.get(6));
            }
        } catch (RdfConsumerException e) {
            throw new IllegalArgumentException(e);
        }
        return converter.toJsonLd().toString();
    }

    /** The framed document, or the error code. */
    public static String frame(String json, String frame, Map<String, String> documents) {
        try {
            return JsonLd.frame(document(json), document(frame)).loader(loader(documents)).get().toString();
        } catch (JsonLdError e) {
            return e.getCode().name();
        }
    }

    /** The compacted document, or the error code. */
    public static String compact(String json, String context, String base, Map<String, String> documents) {
        try {
            return JsonLd.compact(document(json), document(context)).base(base).loader(loader(documents)).get().toString();
        } catch (JsonLdError e) {
            return e.getCode().name();
        }
    }

    private static JsonDocument document(String json) throws JsonLdError {
        return JsonDocument.of(new StringReader(json));
    }

    private static DocumentLoader loader(Map<String, String> documents) {
        return (url, options) -> {
            var json = documents.get(url.toString());
            if (json == null) {
                throw new JsonLdError(JsonLdErrorCode.LOADING_DOCUMENT_FAILED, url.toString());
            }
            var document = document(json);
            document.setDocumentUrl(url);
            return document;
        };
    }

    private static JsonLdOptions options(Map<String, String> documents, Map<String, String> options) {
        var result = new JsonLdOptions(loader(documents));
        options.forEach((name, value) -> {
            switch (name) {
                case "base" -> result.setBase(URI.create(value));
                case "expandContext" -> result.setExpandContext(value);
                case "processingMode" -> result.setProcessingMode(JsonLdVersion.of(value));
                case "documentUrl" -> { }
                default -> throw new IllegalArgumentException(name);
            }
        });
        return result;
    }

    /** Converts language-tagged strings and JSON literals with native types off, as the SDK did. */
    private static final class JsonLd11QuadsToJsonld extends QuadsToJsonld {

        private static final String RDF_JSON = "http://www.w3.org/1999/02/22-rdf-syntax-ns#JSON";

        @Override
        public RdfQuadConsumer quad(String subject, String predicate, String object, String datatype,
                                    String language, String direction, String graph) throws RdfConsumerException {
            if ((language == null && !RDF_JSON.equals(datatype)) || !useNativeTypes) {
                return super.quad(subject, predicate, object, datatype, language, direction, graph);
            }
            useNativeTypes = false;
            try {
                return super.quad(subject, predicate, object, datatype, language, direction, graph);
            } finally {
                useNativeTypes = true;
            }
        }
    }
}
