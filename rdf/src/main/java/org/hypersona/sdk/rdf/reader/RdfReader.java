package org.hypersona.sdk.rdf.reader;

import lombok.AccessLevel;
import org.hypersona.sdk.rdf.ModelWithId;
import org.hypersona.sdk.rdf.context.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Type;
import lombok.Getter;
import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static java.util.function.Predicate.not;

/**
 * Utility class that allows to do some basic operations on an RDF model
 */
public class RdfReader implements ModelWithId {
    private static final ValueFactory valueFactory = SimpleValueFactory.getInstance();

    @Getter
	private final Model model;
    @Getter
    private final Resource idResource;

	public RdfReader(Model model, Resource id) {
		this.model = model;
		this.idResource = id;
	}

	/**
	 * Resolves the root subject Resource from a parsed Model.
	 * If the target class has a @Type annotation, finds the subject with that rdf:type.
	 * Otherwise falls back to the first IRI subject, or first blank node.
	 *
	 * @param model the RDF model to resolve the root subject from
	 * @param targetType the target proxy class
	 * @return the resolved root subject Resource
	 * @throws IllegalArgumentException if no matching subject is found
	 */
	public static Resource resolveRootSubject(Model model, Class<?> targetType) {
		var typeIri = valueFactory.createIRI(Rdf.TYPE);

		var typeAnnotation = targetType.getAnnotation(Type.class);
		if (typeAnnotation != null) {
			var expectedType = valueFactory.createIRI(typeAnnotation.value());
			return model.filter(null, typeIri, expectedType)
					.subjects()
					.stream()
					.findFirst()
					.orElseThrow(() -> new IllegalArgumentException(
							"No subject found with rdf:type %s in model".formatted(typeAnnotation.value())));
		}

		var subjects = model.subjects();
		return subjects.stream()
				.filter(Resource::isIRI)
				.findFirst()
				.or(() -> subjects.stream().findFirst())
				.orElseThrow(() -> new IllegalArgumentException(
						"No subject found in model for type %s".formatted(targetType.getName())));
	}

	/**
	 * Constructs an RdfReader from a ModelWithId.
	 *
	 * @see ModelWithId
	 */
	public static RdfReader fromModelWithId(ModelWithId m) {
		return new RdfReader(m.getModel(), m.getIdResource());
	}

	/**
	 * Creates a mutable {@code @Rdf} proxy backed by an empty model with a blank-node subject.
	 * If the interface carries a {@code @Type} annotation, the corresponding {@code rdf:type} triple
	 * is added to the model automatically.
	 *
	 * @param cl the {@code @Rdf}-annotated interface class
	 * @return a mutable proxy instance
	 * @throws IllegalArgumentException if {@code cl} is not annotated with {@code @Rdf}
	 */
	public static <T> T create(Class<T> cl) {
		return create(cl, valueFactory.createBNode(), null);
	}

	/**
	 * Creates a mutable {@code @Rdf} proxy backed by an empty model with the given IRI as subject.
	 * If the interface carries a {@code @Type} annotation, the corresponding {@code rdf:type} triple
	 * is added to the model automatically.
	 *
	 * @param cl  the {@code @Rdf}-annotated interface class
	 * @param iri the subject IRI string
	 * @return a mutable proxy instance
	 * @throws IllegalArgumentException if {@code cl} is not annotated with {@code @Rdf}
	 */
	public static <T> T create(Class<T> cl, String iri) {
		return create(cl, valueFactory.createIRI(iri), null);
	}

	/**
	 * Creates a mutable {@code @Rdf} proxy backed by an empty model with the given IRI as subject and named graph.
	 * If the interface carries a {@code @Type} annotation, the corresponding {@code rdf:type} triple
	 * is added to the model in the specified named graph automatically.
	 *
	 * @param cl         the {@code @Rdf}-annotated interface class
	 * @param subjectIri the subject IRI string
	 * @param graphIri   the named graph IRI string
	 * @return a mutable proxy instance
	 * @throws IllegalArgumentException if {@code cl} is not annotated with {@code @Rdf}
	 */
	public static <T> T create(Class<T> cl, String subjectIri, String graphIri) {
		return create(cl,
				SimpleValueFactory.getInstance().createIRI(subjectIri),
				SimpleValueFactory.getInstance().createIRI(graphIri));
	}

	/**
	 * Creates a mutable {@code @Rdf} proxy backed by an empty model with an explicit subject {@link Resource}.
	 * If the interface carries a {@code @Type} annotation, the corresponding {@code rdf:type} triple
	 * is added to the model automatically.
	 *
	 * @param cl      the {@code @Rdf}-annotated interface class
	 * @param subject the explicit subject resource
	 * @return a mutable proxy instance
	 * @throws IllegalArgumentException if {@code cl} is not annotated with {@code @Rdf}
	 */
	public static <T> T create(Class<T> cl, Resource subject) {
		return create(cl, subject, null);
	}

	/**
	 * Creates a mutable {@code @Rdf} proxy backed by an empty model with an explicit subject and named graph context.
	 * If the interface carries a {@code @Type} annotation, the corresponding {@code rdf:type} triple
	 * is added to the model in the specified named graph.
	 *
	 * @param cl      the {@code @Rdf}-annotated interface class
	 * @param subject the explicit subject resource
	 * @param graph   the named graph context for all write operations (may be {@code null} for default graph)
	 * @return a mutable proxy instance
	 * @throws IllegalArgumentException if {@code cl} is not annotated with {@code @Rdf}
	 */
	public static <T> T create(Class<T> cl, Resource subject, IRI graph) {
		if (!cl.isAnnotationPresent(org.hypersona.sdk.rdf.reader.annotations.Rdf.class)) {
			throw new IllegalArgumentException("Class %s is not annotated with @Rdf".formatted(cl.getName()));
		}
		var model = new LinkedHashModel();
		var typeAnnotation = cl.getAnnotation(Type.class);
		if (typeAnnotation != null) {
			var typeIri = valueFactory.createIRI(Rdf.TYPE);
			var objectIri = valueFactory.createIRI(typeAnnotation.value());
			if (graph != null) {
				model.add(subject, typeIri, objectIri, graph);
			} else {
				model.add(subject, typeIri, objectIri);
			}
		}
		var mutableReader = new MutableRdfReader(model, subject, graph);
		return mutableReader.createInstance(cl, v -> v);
	}

	/**
	 * Extracts the RdfReader backing a dynamic proxy created by {@link #as(Class)} or {@link #asMutable(Class)}.
	 *
	 * @param proxy the proxy instance
	 * @return the backing RdfReader, or empty if the object is not an RDF proxy
	 */
	public static Optional<RdfReader> fromProxy(Object proxy) {
		if (proxy == null || !Proxy.isProxyClass(proxy.getClass())) {
			return Optional.empty();
		}
		InvocationHandler handler = Proxy.getInvocationHandler(proxy);
		if (handler instanceof RdfReaderInvocationHandler rdfHandler) {
			return Optional.of(rdfHandler.getReaderInstance());
		}
		return Optional.empty();
	}

	/**
	 * Gets the id associated with the underlying model.
	 */
	public String getId() {
	    return Optional.ofNullable(idResource)
	                   .filter(not(Resource::isBNode))
	                   .map(Object::toString)
	                   .orElse(null);
	}

	/**
	 * Gets the type(s) associated with the underlying model.
	 */
	public List<String> getType() {
	    return findStatements(idResource, valueFactory.createIRI(Rdf.TYPE), null)
	            .map(Quad::getString)
	            .toList();
	}

	/**
	 * Tests if the model contains any statements at all.
	 */
	public boolean hasStatements() {
	    return !model.isEmpty();
	}

	/**
	 * Queries a subset of the model's quads using a Query object.
	 *
	 * @see Query
	 */
	public List<Quad> getQuads(Query query) {
	    return findStatements(query)
	            .toList();
	}

	/**
	 * Queries any member of a subset of the model's quads using a Query object (ordinarily used if there's expected to be only one member in that result set).
	 *
	 * @see Query
	 */
	public Optional<Quad> getQuad(Query query) {
	    return getQuads(query).stream()
	                          .findFirst();
	}

	/**
	 * Tests if the model contains any quads at all.
	 */
	public boolean hasQuads(Query query) {
	    return findStatements(query).findAny().isPresent();
	}

	/**
	 * Queries a subset of the model's statements using a Query object.
	 *
	 * @see Query
	 */
	private Stream<Quad> findStatements(Query query) {
	    return findStatements(query.getId(), query.getPredicate(), query.getObject());
	}

	/**
	 * Queries a subset of the model's statements based on a subject, predicate and object.
	 */
	private Stream<Quad> findStatements(Resource id, IRI pred, Value object) {
	    return model.filter(id, pred, object)
	                .stream()
	                .map(StatementQuad::new);
	}

	/**
	 * Creates a new reader from a sub-model contained within this reader's model, by subject
	 *
	 * @return a reader for the model that is a subset of the original model
	 */
    public RdfReader subModelReaderById(Resource id) {
        return subModelReader(id, null);
    }

	/**
	 * Creates a new reader from a sub-model contained within this reader's model, by subject
	 *
	 * @return a reader for the model that is a subset of the original model
	 */
	public RdfReader subModelReaderById(String id) {
		return subModelReaderById(Optional.ofNullable(id)
				.map(valueFactory::createIRI)
				.orElse(null));
	}

	/**
	 * Binds the RdfReader to a mutable @Rdf proxy class backed by a cloned model.
	 * Setter methods on the proxy will write to the cloned model.
	 * The original model is never modified.
	 *
	 * @param cl the @Rdf proxy class
	 * @return a mutable @Rdf proxy class of the given type 'cl'
	 *
	 * @see org.hypersona.sdk.rdf.reader.annotations.Rdf
	 */
	public <T> T asMutable(Class<T> cl) {
		return asMutable(cl, v -> v);
	}

	/**
	 * Binds the RdfReader to a mutable @Rdf proxy class backed by a cloned model, with a custom IRI resolver.
	 * Setter methods on the proxy will write to the cloned model.
	 * The original model is never modified.
	 *
	 * @param cl the @Rdf proxy class
	 * @param resolver the resolver
	 * @return a mutable @Rdf proxy class of the given type 'cl'
	 *
	 * @see org.hypersona.sdk.rdf.reader.annotations.Rdf
	 * @see DynamicResolver
	 */
	public <T> T asMutable(Class<T> cl, DynamicResolver resolver) {
		validateType(cl, resolver);
		var mutableReader = new MutableRdfReader(model, idResource);
		return mutableReader.createInstance(cl, resolver);
	}

	/**
	 * Binds the RdfReader to an @Rdf proxy class, with a custom IRI resolver.
	 *
	 * @param cl the @Rdf proxy class
	 * @param resolver the resolver
	 * @return an @Rdf proxy class of the given type 'cl'
	 *
	 * @see org.hypersona.sdk.rdf.reader.annotations.Rdf
	 * @see DynamicResolver
	 */
    public <T> T as(Class<T> cl, DynamicResolver resolver) {
	    validateType(cl, resolver);
	    
	    return createInstance(cl, resolver);
	}

	/**
	 * Binds the RdfReader to an @Rdf proxy class.
	 *
	 * @param cl the @Rdf proxy class
	 * @return an @Rdf proxy class of the given type 'cl'
	 *
	 * @see org.hypersona.sdk.rdf.reader.annotations.Rdf
	 */
    public <T> T as(Class<T> cl) {
    	// Use identity resolver
    	return as(cl, v -> v);
    }

	/**
	 * Binds the RdfReader to an @Rdf proxy class, with a custom IRI resolver.
	 * Empty if the rdf data does not contain the type from the @Type annotation, if any.
	 *
	 * @param cl the @Rdf proxy class
	 * @param resolver the resolver
	 * @return an @Rdf proxy class of the given type 'cl'
	 *
	 * @see org.hypersona.sdk.rdf.reader.annotations.Rdf
	 * @see DynamicResolver
	 */
	public <T> Optional<T> asOptional(Class<T> cl, DynamicResolver resolver) {
		if(satisfiesTypeAnnotation(cl, resolver)) {
			return Optional.of(createInstance(cl, resolver));
		} else {
			return Optional.empty();
		}
	}

	/**
	 * Binds the RdfReader to an @Rdf proxy class.
	 * Empty if the rdf data does not contain the type from the @Type annotation, if any.
	 *
	 * @param cl the @Rdf proxy class
	 * @return an @Rdf proxy class of the given type 'cl'
	 *
	 * @see org.hypersona.sdk.rdf.reader.annotations.Rdf
	 */
	public <T> Optional<T> asOptional(Class<T> cl) {
		// Use identity resolver
		return asOptional(cl, v -> v);
	}

	@SuppressWarnings("unchecked")
	<T> T createInstance(Class<T> cl, DynamicResolver resolver) {
		return (T) Proxy.newProxyInstance(RdfReader.class.getClassLoader(),
				new Class[] { cl },
				new RdfReaderInvocationHandler(this, resolver, cl));
	}

	private <T> boolean satisfiesTypeAnnotation(Class<T> cl, DynamicResolver resolver) {
		return Optional.ofNullable(cl.getAnnotation(Type.class))
				.map(Type::value)
				.map(resolver::resolve)
				.map(t -> getType().contains(t))
				.orElse(true);
	}

	private <T> void validateType(Class<T> cl, DynamicResolver resolver) {
		if(!satisfiesTypeAnnotation(cl, resolver)) {
			throw new IllegalArgumentException("Cannot create proxy %s: rdf reader is missing type %s".formatted(cl, cl.getAnnotation(Type.class).value()));
		}
	}

	/**
	 * Creates a new reader from a sub-model contained within this reader's model, by predicate
	 *
	 * @return a submodel reader for the first resource that matches the predicate
	 */
	public RdfReader subModelReaderByPredicate(String pred) {
		return subModelReaderByPredicate(pred, false);
	}

	/**
	 * Creates a new reader from a sub-model contained within this reader's model, by predicate.
	 *
	 * @param pred the predicate IRI
	 * @param graphRef when true, the object of the predicate is treated as a named graph reference
	 * @return a submodel reader for the first resource that matches the predicate
	 */
	public RdfReader subModelReaderByPredicate(String pred, boolean graphRef) {
		return new SubModelBuilder(model, this.getIdResource())
				.predicate(Optional.ofNullable(pred)
						.map(valueFactory::createIRI)
						.orElse(null))
				.graphRef(graphRef)
				.build();
	}

    private RdfReader subModelReader(Resource id, String pred) {
    	return new SubModelBuilder(model, this.getIdResource())
	                          .subject(id)
	                          .predicate(Optional.ofNullable(pred)
	                                             .map(valueFactory::createIRI)
	                                             .orElse(null))
	                          .build();
    }

	/**
	 * Applies a transformation to the underlying model.
	 * Does not mutate the underlying model for this reader.
	 *
	 * @param modelTransformation the transformation to apply
	 * @return a reader for the transformed model
	 *
	 * @see ModelTransformation
	 */
	public RdfReader transform(ModelTransformation modelTransformation) {
		return fromModelWithId(modelTransformation.apply(cloneModel(), getIdResource()));
	}

	private Model cloneModel() {
		var clonedModel = new LinkedHashModel();
		clonedModel.addAll(model);

		return clonedModel;
	}
}