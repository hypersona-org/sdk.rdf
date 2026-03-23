package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

class RdfProxyIriTest {

    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();
    private final JsonLdToRdfConverter converter = JsonLdHelper.getJsonLdToRdfConverter();

    @Nested
    class SingleIriValue {

        private final String model = """
                {
                    "@id": "uri:model-id",
                    "uri:ref": { "@id": "http://example.org/resource/1" }
                }
                """;

        public interface ModelProxy {
            @Predicate("uri:ref")
            IRI getRef();
        }

        @Test
        void returnsIriFromModel() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRef(), is(equalTo(VF.createIRI("http://example.org/resource/1"))));
        }
    }

    @Nested
    class SingleUriValue {

        private final String model = """
                {
                    "@id": "uri:model-id",
                    "uri:ref": { "@id": "http://example.org/resource/1" }
                }
                """;

        public interface ModelProxy {
            @Predicate("uri:ref")
            URI getRef();
        }

        @Test
        void returnsUriFromModel() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRef(), is(equalTo(URI.create("http://example.org/resource/1"))));
        }
    }

    @Nested
    class OptionalIriValue {

        public interface ModelProxy {
            @Predicate("uri:ref")
            Optional<IRI> getRef();
        }

        @Test
        void returnsOptionalWithValue() {
            var json = """
                    {
                        "@id": "uri:model-id",
                        "uri:ref": { "@id": "http://example.org/resource/1" }
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRef(), is(Optional.of(VF.createIRI("http://example.org/resource/1"))));
        }

        @Test
        void returnsEmptyOptionalWhenMissing() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRef(), is(Optional.empty()));
        }
    }

    @Nested
    class OptionalUriValue {

        public interface ModelProxy {
            @Predicate("uri:ref")
            Optional<URI> getRef();
        }

        @Test
        void returnsOptionalWithValue() {
            var json = """
                    {
                        "@id": "uri:model-id",
                        "uri:ref": { "@id": "http://example.org/resource/1" }
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRef(), is(Optional.of(URI.create("http://example.org/resource/1"))));
        }

        @Test
        void returnsEmptyOptionalWhenMissing() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRef(), is(Optional.empty()));
        }
    }

    @Nested
    class IriListValue {

        private final String model = """
                {
                    "@id": "uri:model-id",
                    "uri:refs": [
                        { "@id": "http://example.org/resource/1" },
                        { "@id": "http://example.org/resource/2" }
                    ]
                }
                """;

        public interface ModelProxy {
            @Predicate("uri:refs")
            List<IRI> getRefs();
        }

        @Test
        void returnsListOfIris() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRefs(), containsInAnyOrder(
                    VF.createIRI("http://example.org/resource/1"),
                    VF.createIRI("http://example.org/resource/2")));
        }
    }

    @Nested
    class UriListValue {

        private final String model = """
                {
                    "@id": "uri:model-id",
                    "uri:refs": [
                        { "@id": "http://example.org/resource/1" },
                        { "@id": "http://example.org/resource/2" }
                    ]
                }
                """;

        public interface ModelProxy {
            @Predicate("uri:refs")
            List<URI> getRefs();
        }

        @Test
        void returnsListOfUris() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRefs(), containsInAnyOrder(
                    URI.create("http://example.org/resource/1"),
                    URI.create("http://example.org/resource/2")));
        }
    }

    @Nested
    class NullIriValue {

        public interface ModelProxy {
            @Predicate("uri:ref")
            IRI getRef();
        }

        @Test
        void returnsNullWhenPredicateMissing() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getRef(), is(nullValue()));
        }
    }

    @Nested
    class IriSetter {

        public interface MutableModelProxy {
            @Predicate("uri:ref")
            IRI getRef();

            @Predicate("uri:ref")
            void setRef(IRI ref);

            @Predicate("uri:refs")
            List<IRI> getRefs();

            @Predicate("uri:refs")
            void setRefs(List<IRI> refs);
        }

        @Test
        void setsIriValue() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = mutableProxy(json, "uri:model-id", MutableModelProxy.class);
            proxy.setRef(VF.createIRI("http://example.org/new-ref"));
            assertThat(proxy.getRef(), is(equalTo(VF.createIRI("http://example.org/new-ref"))));
        }

        @Test
        void setsIriToNull() {
            var json = """
                    {
                        "@id": "uri:model-id",
                        "uri:ref": { "@id": "http://example.org/resource/1" }
                    }
                    """;
            var proxy = mutableProxy(json, "uri:model-id", MutableModelProxy.class);
            proxy.setRef(null);
            assertThat(proxy.getRef(), is(nullValue()));
        }

        @Test
        void setsIriList() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = mutableProxy(json, "uri:model-id", MutableModelProxy.class);
            proxy.setRefs(List.of(
                    VF.createIRI("http://example.org/ref/1"),
                    VF.createIRI("http://example.org/ref/2")));
            assertThat(proxy.getRefs(), containsInAnyOrder(
                    VF.createIRI("http://example.org/ref/1"),
                    VF.createIRI("http://example.org/ref/2")));
        }
    }

    @Nested
    class UriSetter {

        public interface MutableModelProxy {
            @Predicate("uri:ref")
            URI getRef();

            @Predicate("uri:ref")
            void setRef(URI ref);

            @Predicate("uri:refs")
            List<URI> getRefs();

            @Predicate("uri:refs")
            void setRefs(List<URI> refs);
        }

        @Test
        void setsUriValue() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = mutableProxy(json, "uri:model-id", MutableModelProxy.class);
            proxy.setRef(URI.create("http://example.org/new-ref"));
            assertThat(proxy.getRef(), is(equalTo(URI.create("http://example.org/new-ref"))));
        }

        @Test
        void setsUriList() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = mutableProxy(json, "uri:model-id", MutableModelProxy.class);
            proxy.setRefs(List.of(
                    URI.create("http://example.org/ref/1"),
                    URI.create("http://example.org/ref/2")));
            assertThat(proxy.getRefs(), containsInAnyOrder(
                    URI.create("http://example.org/ref/1"),
                    URI.create("http://example.org/ref/2")));
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(String jsonLd, String id, Class<T> proxyClass) {
        var model = converter.toRdf4jModel(jsonLd);
        var rdfProxy = new RdfProxy(model, VF.createIRI(id));
        return (T) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class[]{proxyClass},
                new RdfProxyInvocationHandler(rdfProxy, x -> x, proxyClass));
    }

    @SuppressWarnings("unchecked")
    private <T> T mutableProxy(String jsonLd, String id, Class<T> proxyClass) {
        var model = converter.toRdf4jModel(jsonLd);
        var rdfProxy = new MutableRdfProxy(model, VF.createIRI(id));
        return (T) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class[]{proxyClass},
                new RdfProxyInvocationHandler(rdfProxy, x -> x, proxyClass));
    }
}
