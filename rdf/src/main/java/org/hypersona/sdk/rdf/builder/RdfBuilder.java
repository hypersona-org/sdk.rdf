package org.hypersona.sdk.rdf.builder;

/**
 * Helps to build an RDF model.
 */
public interface RdfBuilder extends ModelBuilder {

    /**
     * Adds a value for a predicate.
     */
    RdfBuilder value(String predicate, Object value);

    /**
     * Adds an IRI value for a predicate.
     */
    RdfBuilder iri(String predicate, String value);

    /**
     * Adds one or more types to the subject.
     */
    RdfBuilder type(String... type);

    /**
     * Adds a Literal value for a predicate.
     *
     * @see Literal
     */
    RdfBuilder literal(String predicate, Literal literal);

    /**
     * Adds a new node with a specific id for a predicate.
     */
    RdfBuilder node(String id, String predicate);

    /**
     * Adds a new node for a predicate.
     */
    RdfBuilder node(String predicate);
}
