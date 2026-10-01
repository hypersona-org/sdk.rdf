package org.hypersona.sdk.rdf.quarkus;

import jakarta.json.Json;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RdfProducersTest {

    private static final String LWS_CONTEXT = "https://www.w3.org/ns/lws/v1";
    private static final String LWS = "https://www.w3.org/ns/lws#";
    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

    private final RdfProducers producers = new RdfProducers();

    @Test
    void producesJsonLdToRdfConverter() {
        var converter = producers.jsonLdToRdfConverter();
        assertThat(converter).isNotNull();
    }

    @Test
    void producesRdfToJsonLdConverter() {
        var converter = producers.rdfToJsonLdConverter();
        assertThat(converter).isNotNull();
    }

    @Test
    void producesRdfBodyHandler() {
        var jsonLdIn = producers.jsonLdToRdfConverter();
        var jsonLdOut = producers.rdfToJsonLdConverter();
        var handler = producers.rdfBodyHandler(jsonLdIn, jsonLdOut);
        assertThat(handler).isNotNull();
    }

    @Nested
    class BundledContexts {

        private final TestRdfConfig config = new TestRdfConfig(Optional.empty(), false,
                Map.of(LWS_CONTEXT, "contexts/lws-test-v1.jsonld"));

        @Test
        void shouldResolveConfiguredContextFromClasspathWhenReading() {
            // given
            var reader = producers.jsonLdToRdfConverter(config);

            // when
            var model = reader.toRdf4jModel("""
                    {"@context": "https://www.w3.org/ns/lws/v1", "id": "https://h/c/", "type": "Container", "totalItems": 2}
                    """);

            // then
            assertThat(model.filter(VF.createIRI("https://h/c/"), VF.createIRI(LWS + "totalItems"),
                    VF.createLiteral("2", XSD.INTEGER))).hasSize(1);
        }

        @Test
        void shouldResolveConfiguredContextFromClasspathWhenWriting() {
            // given
            var writer = producers.rdfToJsonLdConverter(config);
            var model = new ModelBuilder().subject("https://h/c/")
                    .add(org.eclipse.rdf4j.model.vocabulary.RDF.TYPE, VF.createIRI(LWS + "Container")).build();

            // when
            var json = writer.convert(new RdfProxy(model, VF.createIRI("https://h/c/")),
                    writer.contextBuilder().addContext(LWS_CONTEXT).build());

            // then
            assertThat(json.asJsonObject()).isEqualTo(Json.createObjectBuilder()
                    .add("@context", Json.createArrayBuilder().add(LWS_CONTEXT))
                    .add("id", "https://h/c/")
                    .add("type", "Container")
                    .build());
        }

        @Test
        void shouldAcceptLeadingSlashInResourcePath() {
            // given
            var slashConfig = new TestRdfConfig(Optional.empty(), false,
                    Map.of(LWS_CONTEXT, "/contexts/lws-test-v1.jsonld"));

            // when
            var model = producers.jsonLdToRdfConverter(slashConfig).toRdf4jModel("""
                    {"@context": "https://www.w3.org/ns/lws/v1", "id": "https://h/c/", "type": "Container"}
                    """);

            // then
            assertThat(model).hasSize(1);
        }

        @Test
        void shouldNotLoadUnmappedContexts() {
            // given
            var reader = producers.jsonLdToRdfConverter(config);

            // when / then
            assertThatThrownBy(() -> reader.toRdf4jModel("""
                    {"@context": "https://example.org/not-bundled", "@id": "https://h/c/"}
                    """))
                    .isInstanceOf(JsonLdException.class);
        }

        @Test
        void shouldFailAtStartupWhenConfiguredResourceIsMissing() {
            // given
            var broken = new TestRdfConfig(Optional.empty(), false, Map.of(LWS_CONTEXT, "contexts/missing.jsonld"));

            // when / then
            assertThatThrownBy(() -> producers.jsonLdToRdfConverter(broken))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("quarkus.rdf.json-ld-contexts")
                    .hasMessageContaining("contexts/missing.jsonld")
                    .hasMessageContaining(LWS_CONTEXT);
        }
    }

    @Test
    void shouldFailAtStartupWhenConfiguredResourceIsMalformed() {
        // given
        var broken = new TestRdfConfig(Optional.empty(), false, Map.of(LWS_CONTEXT, "contexts/malformed.jsonld"));

        // when / then
        assertThatThrownBy(() -> producers.rdfToJsonLdConverter(broken))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("quarkus.rdf.json-ld-contexts")
                .hasMessageContaining("contexts/malformed.jsonld")
                .hasMessageContaining(LWS_CONTEXT)
                .hasCauseInstanceOf(com.apicatalog.jsonld.JsonLdError.class);
    }

    @Nested
    class NativeTypes {

        @Test
        void shouldApplyNativeTypesFromConfig() {
            // given
            var config = new TestRdfConfig(Optional.empty(), true, Map.of());

            // when
            var converter = producers.rdfToJsonLdConverter(config);

            // then
            assertThat(converter.isUseNativeTypes()).isTrue();
        }

        @Test
        void shouldKeepValueObjectsByDefault() {
            // when
            var converter = producers.rdfToJsonLdConverter(TestRdfConfig.defaults());

            // then
            assertThat(converter.isUseNativeTypes()).isFalse();
        }
    }
}
