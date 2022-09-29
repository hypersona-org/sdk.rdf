package org.hypersona.sdk.rdf;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

public record ModelWithIdImpl(Model model, Resource idResource) implements ModelWithId {

	public static ModelWithId withIriId(Model model, String id) {
		return new ModelWithIdImpl(model, SimpleValueFactory.getInstance().createIRI(id));
	}

	@Override
	public Model getModel() {
		return model();
	}

	@Override
	public Resource getIdResource() {
		return idResource();
	}
}
