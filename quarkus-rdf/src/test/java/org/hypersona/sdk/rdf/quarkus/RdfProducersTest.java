package org.hypersona.sdk.rdf.quarkus;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RdfProducersTest {

    @Test
    void producesJsonLdToRdfConverter() {
        var producers = new RdfProducers();
        var converter = producers.jsonLdToRdfConverter();
        assertThat(converter).isNotNull();
    }

    @Test
    void producesRdfToJsonLdConverter() {
        var producers = new RdfProducers();
        var converter = producers.rdfToJsonLdConverter();
        assertThat(converter).isNotNull();
    }

    @Test
    void producesRdfBodyHandler() {
        var producers = new RdfProducers();
        var jsonLdIn = producers.jsonLdToRdfConverter();
        var jsonLdOut = producers.rdfToJsonLdConverter();
        var handler = producers.rdfBodyHandler(jsonLdIn, jsonLdOut);
        assertThat(handler).isNotNull();
    }
}
