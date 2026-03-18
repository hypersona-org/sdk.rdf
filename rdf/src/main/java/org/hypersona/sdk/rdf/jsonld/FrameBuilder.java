package org.hypersona.sdk.rdf.jsonld;

import jakarta.json.Json;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonStructure;
import org.eclipse.rdf4j.model.Resource;

import java.net.URI;
import java.util.Optional;

/**
 * Utility class to help build JsonLD frames
 */
public class FrameBuilder {

	private final JsonObjectBuilder jsonBuilder = Json.createObjectBuilder();
	private final JsonArrayBuilder contextBuilder = Json.createArrayBuilder();
	private JsonStructure context;
	private final JsonObjectBuilder graphBuilder = Json.createObjectBuilder();
	private boolean hasGraph;
	private boolean hasContext;

	public FrameBuilder id(URI id) {
		return id(id.toString());
	}
	public FrameBuilder id(Resource id) {
		return Optional.ofNullable(id)
				.filter(Resource::isIRI)
				.map(Resource::toString)
				.map(this::id)
				.orElse(this);
	}
	public FrameBuilder id(String id) {
		jsonBuilder.add("@id", id);
		return this;
	}
	
	public FrameBuilder context(String ctx) {
		contextBuilder.add(ctx);
		hasContext = true;
		return this;
	}
	public FrameBuilder context(JsonStructure ctx) {
		context = ctx;
		return this;
	}
	
	public FrameBuilder graph(String graph) {
		graphBuilder.add(graph, Json.createObjectBuilder());
		hasGraph = true;
		return this;
	}
	
	public FrameBuilder type(String type) {
		jsonBuilder.add("@type", type);
		return this;
	}
	
	public JsonStructure build() {
		if (hasGraph) {
			jsonBuilder.add("@graph", graphBuilder);
		}
		if (context != null) {
			jsonBuilder.add("@context", context);
		}
		else if (hasContext) {
			jsonBuilder.add("@context", contextBuilder);
		}
		return jsonBuilder.build();
	}
}
