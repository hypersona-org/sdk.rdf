package org.hypersona.sdk.rdf.builder;

import org.hypersona.sdk.rdf.ModelWithId;

/**
 * Interface for objects that allow to build Rdf models.  These are
 * helper classes for more easily working with models.
 */
public interface ModelBuilder {

	ModelWithId build();
	
}
