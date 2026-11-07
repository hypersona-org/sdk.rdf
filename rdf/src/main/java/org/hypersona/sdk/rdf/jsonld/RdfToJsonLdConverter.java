package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.serialization.QuadsToJsonld;
import com.apicatalog.rdf.api.RdfConsumerException;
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
     * @param useNativeTypes when {@code true}, a literal is emitted as a JSON number or boolean when its
     *                       lexical form is one Titanium reads back from that JSON value.
     *                       {@code xsd:boolean}, {@code xsd:integer} and {@code xsd:double} then come back as
     *                       the same term: {@code true} and {@code false}; a canonical integer
     *                       ({@link java.math.BigInteger#toString()}) below 10<sup>21</sup>; a double in the
     *                       scientific form Titanium writes, when that number is read back as a double.
     *                       Every other label of those datatypes stays a typed value object, including a label
     *                       {@link Long#parseLong} or {@link Double#parseDouble} cannot read. Conversion does
     *                       not throw.
     *                       <p>
     *                       {@code xsd:int}, {@code xsd:long} and {@code xsd:float} use the same lexical rule.
     *                       Reading those numbers back yields {@code xsd:integer} or {@code xsd:double}.
     *                       <p>
     *                       Native types are applied after expansion. Titanium's own {@code useNativeTypes} flag
     *                       stays off, because that flag rewrites {@code rdf:langString} and drops {@code @language}.
     */
    public RdfToJsonLdConverter(DocumentLoader loader, boolean useNativeTypes) {
        this.loader = loader;
        this.useNativeTypes = useNativeTypes;
    }

    public boolean isUseNativeTypes() {
        return useNativeTypes;
    }

    /**
     * Whether {@link #withNativeTypes(boolean) native types} emit this literal as a JSON number or boolean.
     * {@code datatypeIri} is the full datatype IRI and {@code lexical} is the literal's label.
     */
    public static boolean emitsNativeValue(String datatypeIri, String lexical) {
        return LosslessNativeValues.emits(datatypeIri, lexical);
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
            var quadsToJsonld = new QuadsToJsonld();
            QuadEmitter.create(quadsToJsonld).emit(rdf);
            var expanded = quadsToJsonld.toJsonLd();
            return useNativeTypes ? LosslessNativeValues.apply(expanded) : expanded;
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
