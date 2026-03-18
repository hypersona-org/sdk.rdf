package org.hypersona.sdk.rdf.reader.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Specifies the JSON-LD context URI(s) for an @Rdf proxy interface.
 * Used during JSON-LD serialization to frame the output with the appropriate context.
 * Can be overridden at runtime via a CDI-provided JsonLdContextResolver.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface JsonLdContext {

	String[] value();
}
