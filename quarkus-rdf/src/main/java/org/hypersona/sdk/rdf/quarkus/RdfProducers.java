package org.hypersona.sdk.rdf.quarkus;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;

/**
 * CDI producers for Hypersona RDF infrastructure beans.
 * Add the {@code rdf-quarkus} artifact to your Quarkus application to get
 * these beans auto-wired — no manual construction or subclassing needed.
 */
@ApplicationScoped
public class RdfProducers {

    @Produces
    @ApplicationScoped
    public JsonLdToRdfConverter jsonLdToRdfConverter() {
        return new JsonLdToRdfConverter(null);
    }

    @Produces
    @ApplicationScoped
    public RdfToJsonLdConverter rdfToJsonLdConverter() {
        return new RdfToJsonLdConverter(null);
    }

    @Produces
    @ApplicationScoped
    public RdfBodyHandler rdfBodyHandler(JsonLdToRdfConverter jsonLdConverter,
                                         RdfToJsonLdConverter rdfToJsonLdConverter) {
        return new RdfBodyHandler(jsonLdConverter, rdfToJsonLdConverter);
    }
}
