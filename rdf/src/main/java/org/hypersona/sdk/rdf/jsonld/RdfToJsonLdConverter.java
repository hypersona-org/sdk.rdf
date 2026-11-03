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
import lombok.extern.slf4j.Slf4j;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import java.net.URI;
import java.util.LinkedHashSet;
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
     *                       JSON numbers and booleans (the JSON-LD 1.1 {@code useNativeTypes} option of the
     *                       RDF-to-JSON-LD algorithm, as Titanium implements it). Titanium throws
     *                       {@link NumberFormatException} on an integer label outside the {@code xsd:long} range
     *                       and on a double that is not finite. It keeps an {@code xsd:boolean} label other than
     *                       {@code true} or {@code false}, ignoring case, as a typed value object. Literals of
     *                       other datatypes, except {@code xsd:string}, stay typed value objects.
     */
    public RdfToJsonLdConverter(DocumentLoader loader, boolean useNativeTypes) {
        this.loader = loader;
        this.useNativeTypes = useNativeTypes;
    }

    /**
     * Returns whether {@code xsd:integer}, {@code xsd:int}, {@code xsd:long}, {@code xsd:double}, {@code xsd:float}
     * and {@code xsd:boolean} literals become JSON natives.
     */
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
    	return frame(json, createFrame(rdf, id, context));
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
          var quadsToJsonld = new LanguagePreservingQuadsToJsonld().useNativeTypes(useNativeTypes);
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
     * Titanium 1.7.0 applies its native-types conversion to every literal with a datatype, and a
     * language-tagged string arrives typed {@code rdf:langString}, so its {@code @language} is lost.
     */
    private static final class LanguagePreservingQuadsToJsonld extends QuadsToJsonld {

        @Override
        public RdfQuadConsumer quad(String subject, String predicate, String object, String datatype,
                                    String language, String direction, String graph) throws RdfConsumerException {
            if (language == null || !useNativeTypes) {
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
        
        JsonStructure asJson();
        
    }
    
    public static class JsonStructureContext implements Context {
        private final JsonStructure json;
        
        private JsonStructureContext(JsonStructure json) {
            this.json = json;
        }
        
        @Override
        public JsonStructure asJson() {
            return json;
        }
        
        public static Context of(JsonStructure json) {
            return new JsonStructureContext(json);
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
    		return new JsonStructureContext(contexts.stream()
    		                                        .reduce(Json.createArrayBuilder(),
                                                            JsonArrayBuilder::add,
    		                                                JsonArrayBuilder::addAll)
    		                                        .build());
    	}
    }
    
    public SimpleContextBuilder contextBuilder() {
    	return new SimpleContextBuilder();
    }
}
