package org.hypersona.sdk.rdf.reader.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines a base namespace IRI for an enum type.
 * Each enum constant's IRI is derived by appending the constant's name
 * to the base namespace. Individual constants can override this
 * with {@link RdfValue}.
 *
 * <pre>
 * {@literal @}RdfEnum("http://example.org/status/")
 * public enum Status {
 *     ACTIVE,                                    // → http://example.org/status/ACTIVE
 *     INACTIVE,                                  // → http://example.org/status/INACTIVE
 *     {@literal @}RdfValue("http://example.org/on-hold")
 *     ON_HOLD                                    // → http://example.org/on-hold (override)
 * }
 * </pre>
 *
 * @see RdfValue
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface RdfEnum {
    String value();
}
