package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.ModelWithId;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;

@FunctionalInterface
public interface ModelTransformation {

    ModelWithId apply(Model model, Resource id);
}
