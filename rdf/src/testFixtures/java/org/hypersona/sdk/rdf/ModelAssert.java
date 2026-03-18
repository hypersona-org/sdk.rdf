package org.hypersona.sdk.rdf;

import org.assertj.core.api.AbstractAssert;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

/**
 * AssertJ custom assertion for RDF4J Model, providing readable assertions on triple components.
 */
public class ModelAssert extends AbstractAssert<ModelAssert, Model> {

	private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

	private ModelAssert(Model actual) {
		super(actual, ModelAssert.class);
	}

	public static ModelAssert assertThatModel(Model actual) {
		return new ModelAssert(actual);
	}

	public ModelAssert hasSubject(String iri) {
		isNotNull();
		var subject = VF.createIRI(iri);
		if (!actual.subjects().contains(subject)) {
			failWithMessage("Expected model to contain subject <%s> but it did not.\nSubjects: %s",
					iri, actual.subjects());
		}
		return this;
	}

	public ModelAssert hasPredicate(String iri) {
		isNotNull();
		var predicate = VF.createIRI(iri);
		if (!actual.predicates().contains(predicate)) {
			failWithMessage("Expected model to contain predicate <%s> but it did not.\nPredicates: %s",
					iri, actual.predicates());
		}
		return this;
	}

	public ModelAssert hasObject(Value value) {
		isNotNull();
		if (!actual.objects().contains(value)) {
			failWithMessage("Expected model to contain object <%s> but it did not.\nObjects: %s",
					value, actual.objects());
		}
		return this;
	}

	public ModelAssert hasObjectLiteral(String value) {
		return hasObject(VF.createLiteral(value));
	}

	public ModelAssert hasObjectIRI(String iri) {
		return hasObject(VF.createIRI(iri));
	}

	public ModelAssert containsTriple(String subject, String predicate, String literalValue) {
		isNotNull();
		if (!actual.contains(VF.createIRI(subject), VF.createIRI(predicate), VF.createLiteral(literalValue))) {
			failWithMessage("Expected model to contain triple <%s> <%s> \"%s\" but it did not.",
					subject, predicate, literalValue);
		}
		return this;
	}

	public ModelAssert containsTriple(Resource subject, IRI predicate, Value object) {
		isNotNull();
		if (!actual.contains(subject, predicate, object)) {
			failWithMessage("Expected model to contain triple <%s> <%s> <%s> but it did not.",
					subject, predicate, object);
		}
		return this;
	}

	public ModelAssert isDefaultGraph() {
		isNotNull();
		var hasNamedGraph = actual.stream().anyMatch(st -> st.getContext() != null);
		if (hasNamedGraph) {
			failWithMessage("Expected model to contain only default graph statements but found named graphs.");
		}
		return this;
	}

	public ModelAssert hasSize(int expectedSize) {
		isNotNull();
		if (actual.size() != expectedSize) {
			failWithMessage("Expected model to have size %d but was %d.", expectedSize, actual.size());
		}
		return this;
	}

	public ModelAssert isEmpty() {
		isNotNull();
		if (!actual.isEmpty()) {
			failWithMessage("Expected model to be empty but it contained %d statements.", actual.size());
		}
		return this;
	}
}
