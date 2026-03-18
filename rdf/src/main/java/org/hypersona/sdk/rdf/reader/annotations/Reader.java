package org.hypersona.sdk.rdf.reader.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.hypersona.sdk.rdf.reader.RdfReader;

/**
 * Annotate a method with this so that it returns the RdfReader of the active node.
 *
 * @see RdfReader
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Reader {

}
