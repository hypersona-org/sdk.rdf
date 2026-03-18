package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MediaType;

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
}
