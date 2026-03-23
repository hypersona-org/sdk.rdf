package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.proxy.annotations.Predicate;
import org.hypersona.sdk.rdf.proxy.annotations.Type;

/**
 * A function that allows to remap IRI values specified by proxy annotations as they are read.
 *
 * @see RdfProxy
 * @see Predicate
 * @see Type
 */
@FunctionalInterface
public interface DynamicResolver {

	String resolve(String annotationValue);
}
