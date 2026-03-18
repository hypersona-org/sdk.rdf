package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MediaType;
import org.eclipse.rdf4j.rio.RDFFormat;

/**
 * RDF media type constants for content negotiation.
 */
public final class RdfMediaTypes {

	public static final String APPLICATION_LD_JSON = "application/ld+json";
	public static final String TEXT_TURTLE = "text/turtle";
	public static final String APPLICATION_N_QUADS = "application/n-quads";
	public static final String APPLICATION_RDF_XML = "application/rdf+xml";

	public static final MediaType APPLICATION_LD_JSON_TYPE = MediaType.valueOf(APPLICATION_LD_JSON);
	public static final MediaType TEXT_TURTLE_TYPE = MediaType.valueOf(TEXT_TURTLE);
	public static final MediaType APPLICATION_N_QUADS_TYPE = MediaType.valueOf(APPLICATION_N_QUADS);
	public static final MediaType APPLICATION_RDF_XML_TYPE = MediaType.valueOf(APPLICATION_RDF_XML);

	public static final String[] ALL_RDF_TYPES = {
			APPLICATION_LD_JSON, TEXT_TURTLE, APPLICATION_N_QUADS, APPLICATION_RDF_XML
	};

	private RdfMediaTypes() {}

	/**
	 * Converts a JAX-RS MediaType to its string representation (type/subtype).
	 */
	public static String toMediaTypeString(MediaType mediaType) {
		return mediaType.getType() + "/" + mediaType.getSubtype();
	}

	/**
	 * Returns true if the given media type is JSON-LD.
	 */
	public static boolean isJsonLd(MediaType mediaType) {
		return APPLICATION_LD_JSON.equals(toMediaTypeString(mediaType));
	}

	/**
	 * Converts a JAX-RS MediaType to an RDF4J RDFFormat.
	 *
	 * @throws IllegalArgumentException if the media type is not a supported RDF format
	 */
	public static RDFFormat toRdfFormat(MediaType mediaType) {
		var type = toMediaTypeString(mediaType);
		return switch (type) {
			case TEXT_TURTLE -> RDFFormat.TURTLE;
			case APPLICATION_N_QUADS -> RDFFormat.NQUADS;
			case APPLICATION_RDF_XML -> RDFFormat.RDFXML;
			case APPLICATION_LD_JSON -> throw new IllegalArgumentException(
					"JSON-LD is not handled via RDFFormat, use JsonLdConverter instead");
			default -> throw new IllegalArgumentException("Unsupported RDF media type: " + mediaType);
		};
	}
}
