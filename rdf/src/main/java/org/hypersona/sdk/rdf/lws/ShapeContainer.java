package org.hypersona.sdk.rdf.lws;

import java.net.URI;
import java.net.URISyntaxException;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hypersona.sdk.rdf.ModelWithId;
import org.hypersona.sdk.rdf.ModelWithIdImpl;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.hypersona.sdk.rdf.context.Rdf;
import org.hypersona.sdk.rdf.proxy.RdfProxy;

/**
 * Creating a shape resource also creates the container that holds it.
 * The container is a location: {@code lws:Container} plus {@code dcterms:title}.
 * It does not declare {@code dcterms:conformsTo}. A container URL is not a grant.
 * CREATE on an {@code lws#} type is refused. The server still decides whether the caller may create the shape.
 */
public final class ShapeContainer {

	public static final String LWS = "https://www.w3.org/ns/lws#";
	public static final String CONTAINER = LWS + "Container";
	public static final String TITLE = "http://purl.org/dc/terms/title";
	public static final String CONFORMS_TO = "http://purl.org/dc/terms/conformsTo";

	private ShapeContainer() {
	}

	public static <T> Created create(Class<T> shapeType, String shapeIri, String containerIri, String title) {
		if (shapeType == null) {
			throw new IllegalArgumentException("A shape needs a type");
		}
		if (!shapeType.isAnnotationPresent(Rdf.class)) {
			throw new IllegalArgumentException(shapeType.getName() + " is not a shape");
		}
		Type type = shapeType.getAnnotation(Type.class);
		if (type == null || type.value() == null || type.value().isBlank() || type.value().startsWith(LWS)) {
			throw new IllegalArgumentException("CREATE on an lws# type does not create a container. The shape's own type does.");
		}
		IRI shape = absolute(shapeIri, "shape");
		IRI container = absolute(containerIri, "container");
		if (shape.equals(container)) {
			throw new IllegalArgumentException("The container is a location, not the shape resource");
		}
		if (title == null || title.isBlank()) {
			throw new IllegalArgumentException("A container needs a title");
		}
		T proxy = RdfProxy.create(shapeType, shapeIri);
		ModelWithId shapeModel = RdfProxy.fromProxy(proxy)
				.orElseThrow(() -> new IllegalArgumentException(shapeType.getName() + " is not a shape"));
		var values = SimpleValueFactory.getInstance();
		Model containerModel = new LinkedHashModel();
		containerModel.add(container, values.createIRI(Rdf.TYPE), values.createIRI(CONTAINER));
		containerModel.add(container, values.createIRI(TITLE), values.createLiteral(title));
		return new Created(shapeModel, new ModelWithIdImpl(containerModel, container));
	}

	private static IRI absolute(String value, String role) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException("A " + role + " needs an absolute IRI");
		}
		try {
			if (!new URI(value).isAbsolute()) {
				throw new IllegalArgumentException("A " + role + " needs an absolute IRI");
			}
		} catch (URISyntaxException e) {
			throw new IllegalArgumentException("A " + role + " needs an absolute IRI");
		}
		return SimpleValueFactory.getInstance().createIRI(value);
	}

	public record Created(ModelWithId shape, ModelWithId container) {
	}
}
