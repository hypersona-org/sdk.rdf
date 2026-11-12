package org.hypersona.sdk.rdf.lws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.junit.jupiter.api.Test;

class ShapeContainerTest {

	private static final String SHAPE = "https://example.org/shape/Todo";
	private static final String SHAPE_IRI = "https://example.org/todo/1";
	private static final String CONTAINER_IRI = "https://example.org/store/todos";

	@Test
	void creatingAShapeAlsoCreatesItsContainer() {
		ShapeContainer.Created created = ShapeContainer.create(TodoShape.class, SHAPE_IRI, CONTAINER_IRI, "Todos");

		assertEquals(SHAPE_IRI, created.shape().getIdResource().stringValue());
		assertTrue(created.shape().getModel().contains(null, RDF.TYPE, Simple.iri(SHAPE)));
		assertEquals(CONTAINER_IRI, created.container().getIdResource().stringValue());
		assertTrue(created.container().getModel().contains(null, RDF.TYPE, Simple.iri(ShapeContainer.CONTAINER)));
		assertTrue(created.container().getModel().filter(null, Simple.iri(ShapeContainer.TITLE), null)
				.objects().iterator().next().stringValue().equals("Todos"));
		assertTrue(created.container().getModel().filter(null, Simple.iri(ShapeContainer.CONFORMS_TO), null).isEmpty());
		assertTrue(created.shape().getModel().filter(null, RDF.TYPE, Simple.iri(ShapeContainer.CONTAINER)).isEmpty());
	}

	@Test
	void anLwsTypeABlankTitleAndASharedIriAreRefused() {
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(ContainerShape.class, SHAPE_IRI, CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(Untyped.class, SHAPE_IRI, CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(Plain.class, SHAPE_IRI, CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class, () -> ShapeContainer.create(null, SHAPE_IRI, CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, SHAPE_IRI, CONTAINER_IRI, " "));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, SHAPE_IRI, SHAPE_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, "todo", CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, SHAPE_IRI, "todos", "Todos"));
	}

	@Test
	void aBlankTypeANullTitleAndAnUnusableIriAreRefused() throws Exception {
		var constructor = ShapeContainer.class.getDeclaredConstructor();
		constructor.setAccessible(true);
		assertEquals(ShapeContainer.class, constructor.newInstance().getClass());
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(BlankType.class, SHAPE_IRI, CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, SHAPE_IRI, CONTAINER_IRI, null));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, null, CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, " ", CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, SHAPE_IRI, null, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, SHAPE_IRI, " ", "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, "http://[", CONTAINER_IRI, "Todos"));
		assertThrows(IllegalArgumentException.class,
				() -> ShapeContainer.create(TodoShape.class, SHAPE_IRI, "http://[", "Todos"));
	}

	@Rdf
	@Type("https://example.org/shape/Todo")
	public interface TodoShape {
	}

	@Rdf
	@Type("https://www.w3.org/ns/lws#Container")
	public interface ContainerShape {
	}

	@Rdf
	public interface Untyped {
	}

	@Rdf
	@Type(" ")
	public interface BlankType {
	}

	public interface Plain {
	}

	private static final class Simple {
		private static org.eclipse.rdf4j.model.IRI iri(String value) {
			return org.eclipse.rdf4j.model.impl.SimpleValueFactory.getInstance().createIRI(value);
		}
	}
}
