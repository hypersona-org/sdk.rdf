package org.hypersona.sdk.rdf.builder;

import org.hypersona.sdk.rdf.ModelWithId;

import java.util.Optional;

/**
 * Base class for RDF builders. Extend it with your domain-specific builder classes.
 */
public abstract class AbstractRdfBuilder implements ModelBuilder {
    protected String id;
    
    protected AbstractRdfBuilder() { }
    
    protected AbstractRdfBuilder(String id) { 
        this.id = id;
    }

    @Override
    public ModelWithId build() {
        return build(Optional.ofNullable(id)
                             .map(Rdf4jRdfBuilder::new)
                             .orElseGet(Rdf4jRdfBuilder::new));
    }
    
    protected abstract ModelWithId build(RdfBuilder builder);

}
