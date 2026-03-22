package org.hypersona.sdk.rdf.reader.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotate a method with this so that it returns the RdfProxy of the active node.
 *
 * @see org.hypersona.sdk.rdf.reader.RdfProxy
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface RdfProxy {

}
