package org.hypersona.sdk.rdf;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;

public class ModelTestHelpers {
	
	private ModelTestHelpers() {} 

	public static Model emptyModel() {
		return new ModelBuilder().build();
	}
	
	public static ModelBuilder modelBuilderWithId(Resource id) {
		return new ModelBuilder().subject(id);
	}

	public static ModelBuilder modelBuilderWithId(String id) {
		return modelBuilderWithId(SimpleValueFactory.getInstance().createIRI(id));
	}

	public static ModelBuilder modelBuilderWithId() {
		return modelBuilderWithId(SimpleValueFactory.getInstance().createBNode());
	}

}
