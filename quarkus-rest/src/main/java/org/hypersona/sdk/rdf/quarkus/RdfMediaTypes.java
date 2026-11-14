package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MediaType;
import org.eclipse.rdf4j.rio.RDFFormat;

import java.util.Set;

/**
 * RDF media type constants for content negotiation.
 */
public final class RdfMediaTypes {

	public static final String APPLICATION_LD_JSON = "application/ld+json";
	public static final String TEXT_TURTLE = "text/turtle";
	public static final String APPLICATION_N_QUADS = "application/n-quads";
	public static final String APPLICATION_RDF_XML = "application/rdf+xml";

	/**
	 * W3C Linked Web Storage JSON media type ({@code application/lws+json}): JSON-LD with the LWS context
	 * ({@code https://www.w3.org/ns/lws/v1}). It is not in {@link #KNOWN_TYPES}; add it to
	 * {@code quarkus.rdf.json-ld-aliases} so the reader and writer treat it as JSON-LD.
	 */
	public static final String APPLICATION_LWS_JSON = "application/lws+json";

	public static final Set<String> KNOWN_TYPES = Set.of(
			APPLICATION_LD_JSON, TEXT_TURTLE, APPLICATION_N_QUADS, APPLICATION_RDF_XML);

	public static final MediaType APPLICATION_LD_JSON_TYPE = MediaType.valueOf(APPLICATION_LD_JSON);
	public static final MediaType TEXT_TURTLE_TYPE = MediaType.valueOf(TEXT_TURTLE);
	public static final MediaType APPLICATION_N_QUADS_TYPE = MediaType.valueOf(APPLICATION_N_QUADS);
	public static final MediaType APPLICATION_RDF_XML_TYPE = MediaType.valueOf(APPLICATION_RDF_XML);
	public static final MediaType APPLICATION_LWS_JSON_TYPE = MediaType.valueOf(APPLICATION_LWS_JSON);

	private RdfMediaTypes() {}

	/**
	 * Converts a JAX-RS MediaType to its string representation (type/subtype).
	 */
	public static String toMediaTypeString(MediaType mediaType) {
		return mediaType.getType() + "/" + mediaType.getSubtype();
	}

	/**
	 * Converts a JAX-RS MediaType to an RDF4J RDFFormat.
	 *
	 * @throws IllegalArgumentException if the media type is not a supported RDF format
	 */
	public static RDFFormat toRdfFormat(MediaType mediaType) {
		if (mediaType == null) {
			throw new IllegalArgumentException("Unsupported RDF media type: null");
		}
		var type = toMediaTypeString(mediaType);
		return switch (type) {
			case TEXT_TURTLE -> RDFFormat.TURTLE;
			case APPLICATION_N_QUADS -> RDFFormat.NQUADS;
			case APPLICATION_RDF_XML -> RDFFormat.RDFXML;
			case APPLICATION_LD_JSON -> throw new IllegalArgumentException(
					"JSON-LD is not handled via RDFFormat, use JsonLdToRdfConverter instead");
			default -> throw new IllegalArgumentException("Unsupported RDF media type: " + mediaType);
		};
	}
}
