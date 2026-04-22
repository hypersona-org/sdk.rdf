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
	 */
	public Model parseModel(InputStream input, MediaType mediaType) {
		var type = RdfMediaTypes.toMediaTypeString(mediaType);
		return switch (type) {
			case RdfMediaTypes.APPLICATION_LD_JSON -> parseJsonLd(input);
			default -> {
				var rdfFormat = RdfMediaTypes.toRdfFormat(mediaType);
				try {
					yield Rio.parse(input, rdfFormat);
				} catch (Exception e) {
					throw new RdfBodyException("Failed to parse RDF content as " + mediaType, e);
				}
			}
		};
	}

	/**
	 * Writes an RDF4J Model to an output stream in the given media type format.
	 */
	public void writeModel(Model model, Resource subject, OutputStream output, MediaType mediaType,
						   String[] contextUris) {
		var type = RdfMediaTypes.toMediaTypeString(mediaType);
      if (type.equals(RdfMediaTypes.APPLICATION_LD_JSON) || type.equals(MediaType.APPLICATION_JSON)) {
        writeJsonLd(model, subject, output, contextUris);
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

	private void writeJsonLd(Model model, Resource subject, OutputStream output, String[] contextUris) {
		try {
			var rdfProxy = new RdfProxy(model, subject);
			var context = buildContext(contextUris);
			var jsonStructure = rdfToJsonLdConverter.convert(rdfProxy, context);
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
