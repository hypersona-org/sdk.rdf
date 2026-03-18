package org.hypersona.sdk.rdf.quarkus;

/**
 * CDI interface for overriding JSON-LD context resolution at runtime.
 * Implement this as a CDI bean to override the @JsonLdContext annotation
 * on @Rdf proxy interfaces.
 *
 * <p>Return null to fall back to the annotation-based context.</p>
 */
public interface JsonLdContextResolver {

	/**
	 * Resolves the JSON-LD context URIs for the given @Rdf type.
	 *
	 * @param rdfType the @Rdf-annotated interface class
	 * @return context URIs, or null to fall back to the @JsonLdContext annotation
	 */
	String[] resolveContext(Class<?> rdfType);
}
