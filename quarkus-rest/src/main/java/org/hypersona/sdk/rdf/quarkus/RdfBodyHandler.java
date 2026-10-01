package org.hypersona.sdk.rdf.quarkus;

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
	 * When {@code nativeTypes} is {@code true}, JSON-LD output emits {@code xsd:integer}, {@code xsd:double} and
	 * {@code xsd:boolean} literals as JSON natives; when {@code false}, the converter's own setting applies.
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
			var jsonStructure = converter.convert(rdfProxy, context);
			var writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
			writer.write(jsonStructure.toString());
			writer.flush();
		} catch (Exception e) {
			throw new RdfBodyException("Failed to write JSON-LD content", e);
		}
	}

	private RdfToJsonLdConverter.Context buildContext(String[] contextUris) {
		if (contextUris == null || contextUris.length == 0) {
			return RdfToJsonLdConverter.JsonStructureContext.of(jakarta.json.Json.createArrayBuilder().build());
		}
		var builder = rdfToJsonLdConverter.contextBuilder();
		for (var uri : contextUris) {
			builder.addContext(uri);
		}
		return builder.build();
	}
}
