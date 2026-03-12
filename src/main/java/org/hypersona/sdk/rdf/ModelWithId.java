package org.hypersona.sdk.rdf;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;

/**
 * Represents an RDF model with Id resource specified.
 */
public interface ModelWithId {
	
	Model getModel();
	
	Resource getIdResource();
}
