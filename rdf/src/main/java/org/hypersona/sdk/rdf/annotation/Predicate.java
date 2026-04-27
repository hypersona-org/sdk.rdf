package org.hypersona.sdk.rdf.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotate a method with the predicate iri that should be used to query a model.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Predicate {

    String value();

    /**
     * When true, the object IRI of this predicate is treated as a named graph reference
     * rather than a subject reference. This is used when the predicate points to a named
     * graph containing the target statements (e.g. proof graphs in Verifiable Credentials).
     */
    boolean graph() default false;

    /**
     * XSD datatype IRI to use when serializing this property as an RDF literal.
     * When non-empty, overrides the datatype that would otherwise be inferred from the Java type.
     * Use this when the ontology type cannot be round-tripped through the Java type alone
     * (e.g. {@code xsd:nonNegativeInteger} vs {@code xsd:integer}, both represented as {@code Integer}).
     */
    String datatype() default "";

}
