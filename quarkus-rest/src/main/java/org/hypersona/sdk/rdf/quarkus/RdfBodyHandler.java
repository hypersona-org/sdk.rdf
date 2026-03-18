package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MediaType;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.context.Rdf;
import org.hypersona.sdk.rdf.jsonld.JsonLdConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.reader.RdfReader;
import org.hypersona.sdk.rdf.reader.annotations.Type;

import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Core utility for parsing and writing RDF models in multiple serialization formats.
 */
public class RdfBodyHandler {

	private final JsonLdConverter jsonLdConverter;
	private final RdfToJsonLdConverter rdfToJsonLdConverter;

	public RdfBodyHandler(JsonLdConverter jsonLdConverter, RdfToJsonLdConverter rdfToJsonLdConverter) {
		this.jsonLdConverter = jsonLdConverter;
		this.rdfToJsonLdConverter = rdfToJsonLdConverter;
	}

	/**
	 * Parses an input stream into an RDF4J Model based on the given media type.
	 */
	public Model parseModel(InputStream input, MediaType mediaType) {
		if (isJsonLd(mediaType)) {
			return parseJsonLd(input);
		}
		var rdfFormat = toRdfFormat(mediaType);
		try {
			return Rio.parse(input, rdfFormat);
		} catch (Exception e) {
			throw new RdfBodyException("Failed to parse RDF content as " + mediaType, e);
		}
	}

	/**
	 * Writes an RDF4J Model to an output stream in the given media type format.
	 */
	public void writeModel(Model model, Resource subject, OutputStream output, MediaType mediaType,
						   String[] contextUris) {
		if (isJsonLd(mediaType)) {
			writeJsonLd(model, subject, output, contextUris);
			return;
		}
		var rdfFormat = toRdfFormat(mediaType);
		Rio.write(model, output, rdfFormat);
	}

	/**
	 * Resolves the root subject Resource from a parsed Model.
	 * If the target class has a @Type annotation, finds the subject with that rdf:type.
	 * Otherwise falls back to the first IRI subject, or first blank node.
	 */
	public Resource resolveRootSubject(Model model, Class<?> targetType) {
		var vf = SimpleValueFactory.getInstance();
		var typeIri = vf.createIRI(Rdf.TYPE);

		// Check @Type annotation first
		var typeAnnotation = targetType.getAnnotation(Type.class);
		if (typeAnnotation != null) {
			var expectedType = vf.createIRI(typeAnnotation.value());
			return model.filter(null, typeIri, expectedType)
					.subjects()
					.stream()
					.findFirst()
					.orElse(null);
		}

		// Fall back to first IRI subject, then first blank node
		var subjects = model.subjects();
		return subjects.stream()
				.filter(Resource::isIRI)
				.findFirst()
				.or(() -> subjects.stream().findFirst())
				.orElse(null);
	}

	private boolean isJsonLd(MediaType mediaType) {
		var type = mediaType.getType() + "/" + mediaType.getSubtype();
		return RdfMediaTypes.APPLICATION_LD_JSON.equals(type);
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
			var reader = new RdfReader(model, subject);
			var context = buildContext(contextUris);
			var jsonStructure = rdfToJsonLdConverter.convert(reader, context);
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
		var builder = new RdfToJsonLdConverter(null).contextBuilder();
		for (var uri : contextUris) {
			builder.addContext(uri);
		}
		return builder.build();
	}

	private RDFFormat toRdfFormat(MediaType mediaType) {
		var type = mediaType.getType() + "/" + mediaType.getSubtype();
		return switch (type) {
			case RdfMediaTypes.TEXT_TURTLE -> RDFFormat.TURTLE;
			case RdfMediaTypes.APPLICATION_N_QUADS -> RDFFormat.NQUADS;
			case RdfMediaTypes.APPLICATION_RDF_XML -> RDFFormat.RDFXML;
			default -> throw new IllegalArgumentException("Unsupported RDF media type: " + mediaType);
		};
	}
}
