package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.serialization.QuadsToJsonld;
import com.apicatalog.rdf.api.RdfConsumerException;
import com.apicatalog.rdf.api.RdfQuadConsumer;
import com.apicatalog.rdf.model.RdfDataset;
import com.apicatalog.rdf.model.RdfResource;
import com.apicatalog.rdf.model.RdfTriple;
import com.apicatalog.rdf.primitive.flow.QuadEmitter;
import org.hypersona.sdk.rdf.ModelWithId;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonStructure;
import jakarta.json.JsonValue;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * "Pretty prints" rdf in json-ld using a frame that is created based on a given context and the rdf graph itself.
 *
 * @throws JsonLdException when something goes wrong processing a Json-LD structure.
 */
@Slf4j
public class RdfToJsonLdConverter {
    private final DocumentLoader loader;
    private final boolean useNativeTypes;

    /**
     * Creates a converter that keeps typed literals as JSON-LD value objects
     * (e.g. {@code {"@value": "47", "@type": "xsd:integer"}}).
     */
    public RdfToJsonLdConverter(DocumentLoader loader) {
        this(loader, false);
    }

    /**
     * Creates a converter.
     *
     * @param loader         document loader used to resolve remote contexts while framing
     *                       ({@code null} disables context loading entirely)
     * @param useNativeTypes when {@code true}, {@code xsd:integer}, {@code xsd:int}, {@code xsd:long},
     *                       {@code xsd:double}, {@code xsd:float} and {@code xsd:boolean} literals are emitted as
     *                       JSON numbers and booleans (the JSON-LD 1.1 {@code useNativeTypes} option as Titanium
     *                       1.7 implements it). Conversion then throws an unwrapped {@link NumberFormatException}
     *                       on an integer label {@link Long#parseLong} cannot read, on a double label
     *                       {@link Double#parseDouble} cannot read, and on a non-finite double. An
     *                       {@code xsd:boolean} label other than {@code true} or {@code false}, ignoring case,
     *                       stays a typed value object, as do literals of every other datatype except
     *                       {@code xsd:string}.
     */
    public RdfToJsonLdConverter(DocumentLoader loader, boolean useNativeTypes) {
        this.loader = loader;
        this.useNativeTypes = useNativeTypes;
    }

    public boolean isUseNativeTypes() {
        return useNativeTypes;
    }

    /**
     * Returns a converter with the same document loader and the given native-types setting.
     * Returns {@code this} when the setting is unchanged.
     */
    public RdfToJsonLdConverter withNativeTypes(boolean nativeTypes) {
        return nativeTypes == useNativeTypes ? this : new RdfToJsonLdConverter(loader, nativeTypes);
    }
    
    public JsonStructure convert(RdfDataset rdf, Resource id, Context context) {
        var expanded = fromRdf(rdf);
        log.trace("Generated Json-LD before framing: {}", expanded);
        return frame(expanded, rdf, id, context);
    }
    
    /**
     * Generates an expanded Json-LD structure from an RDF dataset.
     */
    public JsonArray expanded(RdfDataset rdf) {
    	return fromRdf(rdf);
    }

    public JsonStructure convert(RdfDataset rdf, String id, Context context) {
    	return convert(rdf, SimpleValueFactory.getInstance().createIRI(id), context);
    }

    public JsonStructure convert(ModelWithId rdf, Context context) {
    	log.debug("Converting to Json-LD: {} (id: {})", rdf.getModel(), rdf.getIdResource());
    	return convert(RdfUtils.fromModel(rdf.getModel()), rdf.getIdResource(), context);
    }
    
    /**
     * Converts the given model to JsonLD using the specified frame.
     */
    public JsonStructure convert(Model rdf, JsonStructure frame) {
    	log.debug("Converting model of size {} to JsonLD...", rdf.size());
        var expanded = fromRdf(RdfUtils.fromModel(rdf));
        log.debug("Framing JsonLD model...");
        return this.frame(expanded, JsonDocument.of(frame));
    }
    
    private JsonStructure frame(JsonStructure json, RdfDataset rdf, Resource id, Context context) {
    	return withDocumentContext(frame(json, createFrame(rdf, id, context)), context);
    }

    private static JsonStructure withDocumentContext(JsonStructure framed, Context context) {
        if (context.documentContexts().isEmpty() || framed.getValueType() != JsonValue.ValueType.OBJECT) {
            return framed;
        }
        return Json.createObjectBuilder(framed.asJsonObject())
                .add("@context", context.documentContext())
                .build();
    }

    /**
     * One profile IRI is a JSON string. Several are a JSON array, in the given order.
     */
    public static JsonValue documentContextValue(List<String> iris) {
        if (iris.size() == 1) {
            return Json.createValue(iris.get(0));
        }
        var array = Json.createArrayBuilder();
        iris.forEach(array::add);
        return array.build();
    }
    
    private JsonStructure frame(JsonStructure json, Document frame) {
        try {
        	var jc = frame.getJsonContent();
        	if (log.isDebugEnabled() && jc.isPresent()) {
	        	log.debug("Framing JSON structure using frame {}", jc);
        	}
            return JsonLd.frame(JsonDocument.of(json), frame)
                         .loader(loader)
                         .get();
        } catch (JsonLdError e) {
            throw new JsonLdException("Failed to frame rdf to json-ld", e);
        }
    }
    
    private JsonArray fromRdf(RdfDataset rdf) {
        try {
          var quadsToJsonld = new JsonLd11QuadsToJsonld().useNativeTypes(useNativeTypes);
          QuadEmitter.create(quadsToJsonld).emit(rdf);
          return quadsToJsonld.toJsonLd();
        } catch (RdfConsumerException | JsonLdError e) {
            throw new JsonLdException("Failed to map rdf to json-array", e);
        }
    }
    
    /**
     * Frame must include contexts and named graphs in the rdf.
     * 
     * The rdf.getGraphNames returns the resources names that will match
     * the object of the default graphs triples. We can use the predicate
     * of those to define what graphs we need in the frame.
     */
    private Document createFrame(RdfDataset rdf, Resource id, Context context) {
    	var builder = new FrameBuilder()
    			.id(id)
    			.context(context.asJson());
    	if (hasNonDefaultGraphs(rdf)) {
    		getGraphs(rdf).forEach(builder::graph);
    	}
    	return JsonDocument.of(builder.build());
    }
    
    private boolean hasNonDefaultGraphs(RdfDataset rdf) {
        return rdf.defaultGraph()
                  .stream()
                  .anyMatch(tr -> isGraphTriple(tr, rdf));
    }
    
    private Stream<String> getGraphs(RdfDataset rdf) {
        return rdf.defaultGraph()
                  .stream()
                  .filter(tr -> isGraphTriple(tr, rdf))
                  .map(RdfTriple::predicate)
                  .map(RdfResource::value);
    }
    
    private boolean isGraphTriple(RdfTriple triple, RdfDataset rdf) {
        return rdf.graphNames().contains(triple.object());
    }

    /**
     * Titanium 1.7.0 applies its native-types conversion to every literal with a datatype and only then looks for
     * the JSON-LD 1.1 forms. With native types on, a language-tagged string arrives typed {@code rdf:langString}, so
     * its {@code @language} is lost, and an {@code rdf:JSON} literal stays a string typed {@code rdf:JSON} instead of
     * the JSON it holds ({@code "@type": "@json"}). Both are converted with native types off.
     */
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

    public interface Context {

        /** Context used to frame and compact. This is what the frame's {@code @context} receives. */
        JsonStructure asJson();

        /**
         * Profile IRIs to write as the framed document's {@code @context}.
         * Empty means {@link #asJson()} is already that value.
         */
        default List<String> documentContexts() {
            return List.of();
        }

        /**
         * Document {@code @context}. One declared profile IRI is a string. Several are an array.
         */
        default JsonValue documentContext() {
            var iris = documentContexts();
            if (iris.isEmpty()) {
                return asJson();
            }
            return documentContextValue(iris);
        }
    }

    public static class JsonStructureContext implements Context {
        private final JsonStructure json;
        private final List<String> documentContexts;

        private JsonStructureContext(JsonStructure json, List<String> documentContexts) {
            this.json = json;
            this.documentContexts = documentContexts;
        }

        @Override
        public JsonStructure asJson() {
            return json;
        }

        @Override
        public List<String> documentContexts() {
            return documentContexts;
        }

        public static Context of(JsonStructure json) {
            return of(json, List.of());
        }

        /**
         * {@code json} compacts the document. A non-empty {@code documentContexts} list replaces
         * the framed {@code @context}.
         */
        public static Context of(JsonStructure json, List<String> documentContexts) {
            List<String> iris = documentContexts == null ? List.of() : List.copyOf(documentContexts);
            return new JsonStructureContext(json, iris);
        }
    }

    /**
     * Context builder that creates a context that is a list or uri's
     */
    public static class SimpleContextBuilder {
        // Insertion order matters: later JSON-LD contexts override (or are blocked by protected) earlier terms.
        private final Set<String> contexts = new LinkedHashSet<>();
        
    	public SimpleContextBuilder addContext(String uri) {
    	    contexts.add(uri);
    		return this;
    	}
    	
    	public SimpleContextBuilder addContext(URI uri) {
    		return addContext(uri.toString());
    	}
    	
    	public Context build() {
    		var array = contexts.stream()
    		                    .reduce(Json.createArrayBuilder(),
                                    JsonArrayBuilder::add,
    		                            JsonArrayBuilder::addAll)
    		                    .build();
    		return JsonStructureContext.of(array, List.copyOf(contexts));
    	}
    }
    
    public SimpleContextBuilder contextBuilder() {
    	return new SimpleContextBuilder();
    }
}
