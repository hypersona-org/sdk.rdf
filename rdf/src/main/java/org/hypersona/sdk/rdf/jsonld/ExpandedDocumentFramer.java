package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdErrorCode;
import com.apicatalog.jsonld.JsonLdOptions;
import com.apicatalog.jsonld.compaction.Compaction;
import com.apicatalog.jsonld.context.ActiveContext;
import com.apicatalog.jsonld.flattening.NodeMap;
import com.apicatalog.jsonld.flattening.NodeMapBuilder;
import com.apicatalog.jsonld.framing.Frame;
import com.apicatalog.jsonld.framing.Framing;
import com.apicatalog.jsonld.framing.FramingState;
import com.apicatalog.jsonld.json.JsonMapBuilder;
import com.apicatalog.jsonld.json.JsonProvider;
import com.apicatalog.jsonld.json.JsonUtils;
import com.apicatalog.jsonld.lang.BlankNode;
import com.apicatalog.jsonld.lang.Keywords;
import com.apicatalog.jsonld.processor.ProcessingRuntime;
import jakarta.json.*;
import lombok.AllArgsConstructor;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.Stream;

/**
 * Refactoring of the Titanium JsonLD framer that assumes the input has already been expanded.
 * This is added as an optimization because about half the time for the framing operation is
 * spent in the expansion phase (and the other half compacting the result).  Since we're
 * starting off from an RDF statement set, we could generate an already-expanded Json-LD document
 * and speed up the whole process.  The frame could be pre-expanded.
 *
 * So this is essentially the same as the Titanium FramingProcessor implementation, but without
 * the expansion step.  
 *
 * For the original code, see <a href="https://github.com/filip26/titanium-json-ld/">Github - Titanium JSON-LD</a>.
 */
@AllArgsConstructor
public class ExpandedDocumentFramer {
	
	private final ExpandedDocument input;
	private final ExpandedDocument frame;
	private final JsonLdOptions options;

	public JsonObject frame() throws JsonLdError {
        if (frame == null) {
            throw new JsonLdError(JsonLdErrorCode.LOADING_DOCUMENT_FAILED, "Frame or Frame.Document is null.");
        }
        
        final JsonObject frameObject = frameObject();
        final JsonValue context = createContext(frameObject);

        // 10-11.
        final ActiveContext activeContext = activeContext(context);

        // 13.
        final List<String> frameKeysExpanded = new ArrayList<>();

        for (final String key : frameObject.keySet()) {
            frameKeysExpanded.add(activeContext.uriExpansion().vocab(true).expand(key));
        }

        boolean frameDefault = frameKeysExpanded.contains(Keywords.GRAPH);

        // 14.
        final FramingState state = framingState(frameDefault);

        // 15.
        final JsonMapBuilder resultMap = JsonMapBuilder.create();

        // 16.
        Framing.with(state,
                    new ArrayList<>(state.getGraphMap().subjects(state.getGraphName())),
                    Frame.of(frame.expandedDocument()),
                    resultMap,
                    null
                    )
                .ordered(options.isOrdered())
                .frame();

        Stream<JsonValue> result = resultMap.valuesToArray().stream();

        // 17. - remove blank @id
        if (!activeContext.runtime().isV10()) {

            final List<String> remove = findBlankNodes(resultMap.valuesToArray());

            if (!remove.isEmpty()) {
                result = result.map(v -> ExpandedDocumentFramer.removeBlankIdKey(v, remove));
            }
        }

        // 18. - remove preserve
        final JsonArrayBuilder filtered = JsonProvider.instance().createArrayBuilder();

        result.map(ExpandedDocumentFramer::removePreserve).forEach(filtered::add);

        // 19.
        JsonValue compactedResults = Compaction
                                            .with(activeContext)
                                            .compactArrays(options.isCompactArrays())
                                            .ordered(options.isOrdered())
                                            .compact(filtered.build());

        // 19.1. and 19.2.
        compactedResults = asObject(compactedResults, activeContext);

        // 20.
        compactedResults = replaceNull(compactedResults);

        // 21.
        if (!omitGraph(activeContext) && !compactedResults.asJsonObject().containsKey(Keywords.GRAPH)) {
            compactedResults = inGraph(compactedResults);
        }

        // 19.3.
        if (!JsonUtils.isEmptyArray(context) && !JsonUtils.isEmptyObject(context)) {
            compactedResults = JsonProvider.instance().createObjectBuilder(compactedResults.asJsonObject()).add(Keywords.CONTEXT, context).build();
        }

        return compactedResults.asJsonObject();
	}

    /** Step 14: the framing state, on the default graph when the frame names {@code @graph}, else on the merged one. */
    private FramingState framingState(boolean frameDefault) throws JsonLdError {
        final FramingState state = new FramingState();

        state.setEmbed(options.getEmbed());     // 14.1.
        state.setEmbedded(false);               // 14.2.
        state.setExplicitInclusion(options.isExplicit());   // 14.3.
        state.setRequireAll(options.isRequiredAll());       // 14.4.
        state.setOmitDefault(options.isOmitDefault());      // 14.5.

        state.setGraphMap(NodeMapBuilder.with(input.expandedDocument(), new NodeMap()).build());   // 14.7.

        if (frameDefault) {
            state.setGraphName(Keywords.DEFAULT); // 14.6.

        } else {
            state.setGraphName(Keywords.MERGED);
            state.getGraphMap().merge();
        }
        return state;
    }

    /** Steps 19.1 and 19.2: an empty array becomes an empty object, any other array the value of {@code @graph}. */
    private static JsonValue asObject(JsonValue compactedResults, ActiveContext activeContext) throws JsonLdError {
        if (JsonUtils.isEmptyArray(compactedResults)) {
            return JsonValue.EMPTY_JSON_OBJECT;
        }
        if (JsonUtils.isArray(compactedResults)) {
            final String key = activeContext.uriCompaction().vocab(true).compact(Keywords.GRAPH);
            return JsonProvider.instance().createObjectBuilder().add(key, compactedResults).build();
        }
        return compactedResults;
    }

    /** The omitGraph option, which defaults to true in JSON-LD 1.1 processing mode. */
    private boolean omitGraph(ActiveContext activeContext) {
        return options.isOmitGraph() == null ? activeContext.runtime().isV11() : options.isOmitGraph();
    }

    /** Step 21: the result as the only member of {@code @graph}, or an empty {@code @graph} for an empty result. */
    private static JsonValue inGraph(JsonValue compactedResults) {
        final JsonArrayBuilder graph = JsonProvider.instance().createArrayBuilder();
        if (!compactedResults.asJsonObject().isEmpty()) {
            graph.add(compactedResults);
        }
        return JsonProvider.instance().createObjectBuilder().add(Keywords.GRAPH, graph).build();
    }
	
	private JsonObject frameObject() throws JsonLdError {
        final JsonStructure frameStructure =
                frame
                	.document()
                    .getJsonContent()
                    .orElseThrow(() -> new JsonLdError(JsonLdErrorCode.LOADING_DOCUMENT_FAILED, "Frame is not JSON object but null."));
		
		if (JsonUtils.isNotObject(frameStructure)) {
			throw new JsonLdError(JsonLdErrorCode.LOADING_DOCUMENT_FAILED, "Frame is not JSON object but [" + frameStructure + "].");
		}
		
		return frameStructure.asJsonObject();
	}
	
	private JsonValue createContext(JsonObject frameObject) {
		JsonValue context = JsonValue.EMPTY_JSON_OBJECT;
		
		if (frameObject.containsKey(Keywords.CONTEXT)) {
			context = frameObject.get(Keywords.CONTEXT);
		}
		return context;
	}
	
	private URI getContextBase() {
		var doc = frame.document();
        return (doc.getContextUrl() != null)
                ? doc.getDocumentUrl()
                : options.getBase();
	}
	
	private ActiveContext activeContext(JsonValue context) throws JsonLdError {
        var contextBase = getContextBase();
		var doc = input.document();
        return new ActiveContext(doc.getDocumentUrl(), doc.getDocumentUrl(), ProcessingRuntime.of(options))
        		.newContext()
        		.create(context, contextBase);
	}

    private static JsonValue removePreserve(JsonValue value) {

        if (JsonUtils.isScalar(value)) {
            return value;
        }

        if (JsonUtils.isArray(value)) {

            final JsonArrayBuilder array = JsonProvider.instance().createArrayBuilder();

            value.asJsonArray().forEach(item -> array.add(removePreserve(item)));

            return array.build();
        }

        final JsonObjectBuilder object = JsonProvider.instance().createObjectBuilder();

        for (final Entry<String, JsonValue> entry : value.asJsonObject().entrySet()) {

            if (Keywords.PRESERVE.equals(entry.getKey())) {

                return entry.getValue().asJsonArray().get(0);
            }
            object.add(entry.getKey(), removePreserve(entry.getValue()));
        }

        return object.build();
    }

    private static JsonValue replaceNull(JsonValue value) {

        if (JsonUtils.isString(value) && Keywords.NULL.equals(((JsonString)value).getString())) {
            return JsonValue.NULL;

        } else if (JsonUtils.isScalar(value)) {
            return value;

        } else if (JsonUtils.isArray(value)) {

            final JsonArrayBuilder array = JsonProvider.instance().createArrayBuilder();

            value.asJsonArray().forEach(item -> array.add(replaceNull(item)));

            final JsonArray result = array.build();

            return result.size() != 1 || JsonUtils.isNotNull(result.get(0)) ? result : JsonValue.EMPTY_JSON_ARRAY;
        }

        final JsonObjectBuilder object = JsonProvider.instance().createObjectBuilder();

        value.asJsonObject().forEach((key, value1) -> object.add(key, replaceNull(value1)));

        return object.build();
    }

    private static JsonValue removeBlankIdKey(JsonValue value, List<String> blankNodes) {

        if (JsonUtils.isScalar(value)) {
            return value;
        }

        if (JsonUtils.isArray(value)) {

            final JsonArrayBuilder array = JsonProvider.instance().createArrayBuilder();

            value.asJsonArray().forEach(item -> array.add(removeBlankIdKey(item, blankNodes)));

            return array.build();
        }

        final JsonObjectBuilder object = JsonProvider.instance().createObjectBuilder();

        for (final Entry<String, JsonValue> entry : value.asJsonObject().entrySet()) {

            if (Keywords.ID.equals(entry.getKey())
                    && JsonUtils.isString(entry.getValue())
                    && blankNodes.contains(((JsonString)entry.getValue()).getString())) {

                    continue;
            }

            object.add(entry.getKey(), removeBlankIdKey(entry.getValue(), blankNodes));
        }

        return object.build();
    }
	
    private static List<String> findBlankNodes(final JsonArray array) {

        Map<String, Integer> candidates = new HashMap<>();

        array.forEach(v -> findBlankNodes(v, candidates));

        return candidates.entrySet().stream().filter(e -> e.getValue() == 1).map(Entry::getKey).toList();
    }

    private static void findBlankNodes(JsonValue value, final Map<String, Integer> blankNodes) {

        if (JsonUtils.isString(value)) {

            if (BlankNode.isWellFormed(((JsonString)value).getString())) {
                blankNodes.merge(((JsonString)value).getString(), 1, Integer::sum);
            }

            return;
        }

        if (JsonUtils.isScalar(value)) {
            return;
        }

        if (JsonUtils.isArray(value)) {
            for (JsonValue item : value.asJsonArray()) {
                findBlankNodes(item, blankNodes);
            }
            return;
        }

        for (Entry<String, JsonValue> entry : value.asJsonObject().entrySet()) {
            findBlankNodes(entry.getValue(), blankNodes);
        }
    }
}
