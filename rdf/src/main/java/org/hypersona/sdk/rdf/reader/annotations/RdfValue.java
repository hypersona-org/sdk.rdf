package org.hypersona.sdk.rdf.reader.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Maps an enum constant to a specific RDF IRI.
 * Can be used on individual enum constants to define their IRI mapping.
 * When used together with {@link RdfEnum}, this annotation overrides
 * the namespace-derived IRI for that specific constant.
 *
 * @see RdfEnum
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface RdfValue {
    String value();
}
