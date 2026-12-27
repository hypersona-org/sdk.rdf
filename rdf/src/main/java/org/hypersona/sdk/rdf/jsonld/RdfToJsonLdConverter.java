package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.loader.DocumentLoader;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonStructure;
import jakarta.json.JsonValue;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hypersona.sdk.rdf.ModelWithId;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;

import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
     *                       JSON numbers and booleans (the JSON-LD 1.1 {@code useNativeTypes} option). A label
     *                       {@link Long#parseLong} or {@link Double#parseDouble} cannot read, a double that is not
     *                       finite, and an {@code xsd:boolean} label other than {@code true} or {@code false}, ignoring
     *                       case, stay typed value objects, as do literals of every other datatype except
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
    
    public JsonStructure convert(Model rdf, Resource id, Context context) {
        return withDocumentContext(convert(rdf, createFrame(rdf, id, context)), context);
    }

    /**
     * Generates an expanded Json-LD structure from an RDF model.
     */
    public JsonArray expanded(Model rdf) {
        return JsonLdDocuments.toJson(ExpandedDocumentBuilder.build(rdf, useNativeTypes)).asJsonArray();
    }

    public JsonStructure convert(Model rdf, String id, Context context) {
    	return convert(rdf, SimpleValueFactory.getInstance().createIRI(id), context);
    }

    public JsonStructure convert(ModelWithId rdf, Context context) {
    	return convert(rdf.getModel(), rdf.getIdResource(), context);
    }

    /**
     * Converts the given model to JsonLD using the specified frame.
     */
    public JsonStructure convert(Model rdf, JsonStructure frame) {
        log.debug("Converting model of size {} to JsonLD...", rdf.size());
        var expanded = ExpandedDocumentBuilder.build(rdf, useNativeTypes);
        log.debug("Framing JsonLD model...");
        try {
            var framed = JsonLd.frame(
                    JsonLdDocuments.document(expanded),
                    JsonLdDocuments.of(frame),
                    JsonLdToRdfConverter.options(loader));
            return JsonLdDocuments.toJson(JsonLdDocuments.withContextLast(framed)).asJsonObject();
        } catch (com.apicatalog.jsonld.JsonLdException e) {
            throw new JsonLdException("Failed to frame rdf to json-ld", e);
        } catch (UnsupportedOperationException | NullPointerException | ClassCastException e) {
            // Titanium 2.0.1 has no other answer to some contexts, such as an index map for an item that is a list.
            throw new JsonLdException("Failed to frame rdf to json-ld with this context", e);
        }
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
    
    /**
     * Frame must include contexts and named graphs in the rdf.
     *
     * The contexts of the model are the resources names that will match
     * the object of the default graphs triples. We can use the predicate
     * of those to define what graphs we need in the frame.
     */
    private static JsonStructure createFrame(Model rdf, Resource id, Context context) {
        var builder = new FrameBuilder()
                .id(id)
                .context(context.asJson());
        var graphs = rdf.contexts();
        rdf.filter(null, null, null, (Resource) null).stream()
                .filter(statement -> statement.getObject() instanceof Resource object && graphs.contains(object))
                .map(statement -> statement.getPredicate().stringValue())
                .forEach(builder::graph);
        return builder.build();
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
