package org.hypersona.sdk.rdf.builder;

import org.hypersona.sdk.rdf.ModelWithId;
import org.hypersona.sdk.rdf.ModelWithIdImpl;
import org.hypersona.sdk.rdf.context.Rdf;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;

import java.util.Arrays;

public class Rdf4jRdfBuilder implements RdfBuilder {
    private static final ValueFactory vf = SimpleValueFactory.getInstance();
    
    private final Resource id;
    private final ModelBuilder builder;
    
    public Rdf4jRdfBuilder() {
        this.id = vf.createBNode();
        this.builder = new ModelBuilder();
    }
    
    public Rdf4jRdfBuilder(String id) {
        this.id = vf.createIRI(id);
        this.builder = new ModelBuilder();
    }
    
    Rdf4jRdfBuilder(Resource id, ModelBuilder builder) {
        this.id = id;
        this.builder = builder;
    }

    @Override
    public ModelWithId build() {
        return new ModelWithIdImpl(builder.build(), id);
    }

    @Override
    public RdfBuilder value(String predicate, Object value) {
        if(value != null) {
            builder.add(id, vf.createIRI(predicate), value);
        }
        return this;
    }

    @Override
    public RdfBuilder iri(String predicate, String value) {
        if(value != null) {
            return value(predicate, vf.createIRI(value));
        }
        return this;
    }

    @Override
    public RdfBuilder type(String... type) {
        Arrays.stream(type)
              .forEach(t -> iri(Rdf.TYPE, t));
        return this;
    }
    
    @Override
    public RdfBuilder literal(String predicate, Literal literal) {
        return value(predicate, createLiteral(literal));
    }
    
    private Value createLiteral(Literal literal) {
        if(literal != null) {
            if(literal.lang() != null) {
                return vf.createLiteral(literal.value(), literal.lang());
            }
            if(literal.datatype() != null) {
                return vf.createLiteral(literal.value(), vf.createIRI(literal.datatype()));
            }
            return vf.createLiteral(literal.value());
        }
        return null;
    }

    @Override
    public RdfBuilder node(String id, String predicate) {
        var resource = vf.createIRI(id);
        value(predicate, resource);
        return new Rdf4jRdfBuilder(resource, builder);
    }

    @Override
    public RdfBuilder node(String predicate) {
        var resource = vf.createBNode();
        value(predicate, resource);
        return new Rdf4jRdfBuilder(resource, builder);
    }

}
