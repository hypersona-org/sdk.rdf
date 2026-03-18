package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Type;

/**
 * A function that allows to remap IRI values specified by proxy annotations as they are read.
 *
 * @see RdfReader
 * @see Predicate
 * @see Type
 */
@FunctionalInterface
public interface DynamicResolver {

	String resolve(String annotationValue);
}
