package org.hypersona.sdk.rdf.quarkus;

import jakarta.json.JsonStructure;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.proxy.RdfProxy;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

/**
 * Core utility for parsing and writing RDF models in multiple serialization formats.
 */
public class RdfBodyHandler {

	private final JsonLdToRdfConverter jsonLdConverter;
	private final RdfToJsonLdConverter rdfToJsonLdConverter;

	public RdfBodyHandler(JsonLdToRdfConverter jsonLdConverter, RdfToJsonLdConverter rdfToJsonLdConverter) {
		this.jsonLdConverter = jsonLdConverter;
		this.rdfToJsonLdConverter = rdfToJsonLdConverter;
	}

	/**
	 * Parses an input stream into an RDF4J Model based on the given media type.
	 * Pass {@code isJsonLd=true} for any media type that should be treated as JSON-LD,
	 * including vendor aliases and {@code application/json} when configured.
	 */
	public Model parseModel(InputStream input, MediaType mediaType, boolean isJsonLd) {
		if (isJsonLd) {
			return parseJsonLd(input);
		}
		var rdfFormat = RdfMediaTypes.toRdfFormat(mediaType);
		try {
			return Rio.parse(input, rdfFormat);
		} catch (Exception e) {
			throw new RdfBodyException("Failed to parse RDF content as " + mediaType, e);
		}
	}

	/**
	 * Writes an RDF4J Model to an output stream in the given media type format.
	 * Pass {@code isJsonLd=true} for any media type that should be treated as JSON-LD,
	 * including vendor aliases and {@code application/json} when configured.
	 */
	public void writeModel(Model model, Resource subject, OutputStream output, MediaType mediaType,
						   String[] contextUris, boolean isJsonLd) {
		writeModel(model, subject, output, mediaType, contextUris, isJsonLd, false);
	}

	/**
	 * Writes an RDF4J Model like {@link #writeModel(Model, Resource, OutputStream, MediaType, String[], boolean)}.
	 * When {@code nativeTypes} is {@code true}, JSON-LD output emits a literal as a JSON number or boolean when
	 * its lexical form is one Titanium reads back from that value; when {@code false}, the converter's own
	 * setting applies.
	 */
	public void writeModel(Model model, Resource subject, OutputStream output, MediaType mediaType,
						   String[] contextUris, boolean isJsonLd, boolean nativeTypes) {
		if (isJsonLd) {
			var converter = nativeTypes ? rdfToJsonLdConverter.withNativeTypes(true) : rdfToJsonLdConverter;
			writeJsonLd(converter, model, subject, output, contextUris);
		} else {
			var rdfFormat = RdfMediaTypes.toRdfFormat(mediaType);
			try {
				Rio.write(model, output, rdfFormat);
			} catch (Exception e) {
				throw new RdfBodyException("Failed to write RDF content as " + mediaType, e);
			}
		}
	}

	/**
	 * Writes an RDF4J Model as JSON-LD framed with the given frame instead of the generated one.
	 * When {@code nativeTypes} is {@code true}, a literal becomes a JSON number or boolean when its lexical form
	 * is one Titanium reads back from that value; when {@code false}, the converter's own setting applies.
	 */
	public void writeFramedJsonLd(Model model, JsonStructure frame, OutputStream output, boolean nativeTypes) {
		try {
			var converter = nativeTypes ? rdfToJsonLdConverter.withNativeTypes(true) : rdfToJsonLdConverter;
			write(converter.convert(model, frame), output);
		} catch (Exception e) {
			throw new RdfBodyException("Failed to write JSON-LD content", e);
		}
	}

	/**
	 * Builds the JSON-LD context for the given context URIs.
	 * {@code asJson()} is an array of those URIs, in order, which framing loads. An empty list is an empty array.
	 * The framed document's {@code @context} is a string when one URI is declared and that array when several are.
	 */
	public RdfToJsonLdConverter.Context buildContext(String[] contextUris) {
		if (contextUris == null || contextUris.length == 0) {
			return RdfToJsonLdConverter.JsonStructureContext.of(jakarta.json.Json.createArrayBuilder().build());
		}
		var builder = rdfToJsonLdConverter.contextBuilder();
		for (var uri : contextUris) {
			builder.addContext(uri);
		}
		return builder.build();
	}

	private Model parseJsonLd(InputStream input) {
		try {
			var json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
			return jsonLdConverter.toRdf4jModel(json);
		} catch (Exception e) {
			throw new RdfBodyException("Failed to parse JSON-LD content", e);
		}
	}

	private void writeJsonLd(RdfToJsonLdConverter converter, Model model, Resource subject, OutputStream output,
							 String[] contextUris) {
		try {
			var rdfProxy = new RdfProxy(model, subject);
			var context = buildContext(contextUris);
			write(converter.convert(rdfProxy, context), output);
		} catch (Exception e) {
			throw new RdfBodyException("Failed to write JSON-LD content", e);
		}
	}

	private static void write(JsonStructure json, OutputStream output) throws java.io.IOException {
		var writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
		writer.write(json.toString());
		writer.flush();
	}
}
