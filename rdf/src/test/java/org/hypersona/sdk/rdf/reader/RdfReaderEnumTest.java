package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.jsonld.JsonLdConverter;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.RdfEnum;
import org.hypersona.sdk.rdf.reader.annotations.RdfValue;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

class RdfReaderEnumTest {

    private final JsonLdConverter converter = JsonLdHelper.getJsonLdConverter();

    @RdfEnum("http://example.org/status/")
    public enum Status {
        ACTIVE, INACTIVE
    }

    public enum Priority {
        @RdfValue("http://example.org/priority/low")
        LOW,
        @RdfValue("http://example.org/priority/high")
        HIGH
    }

    @RdfEnum("http://example.org/color/")
    public enum ColorWithOverride {
        RED,
        @RdfValue("http://example.org/custom-blue")
        BLUE
    }

    @Nested
    class SingleEnumValue {

        private final String model = """
                {
                    "@id": "uri:model-id",
                    "uri:status": { "@id": "http://example.org/status/ACTIVE" }
                }
                """;

        public interface ModelProxy {
            @Predicate("uri:status")
            Status getStatus();
        }

        @Test
        void returnsEnumFromIri() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getStatus(), is(Status.ACTIVE));
        }
    }

    @Nested
    class SingleEnumWithRdfValue {

        private final String model = """
                {
                    "@id": "uri:model-id",
                    "uri:priority": { "@id": "http://example.org/priority/high" }
                }
                """;

        public interface ModelProxy {
            @Predicate("uri:priority")
            Priority getPriority();
        }

        @Test
        void returnsEnumFromExplicitRdfValue() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getPriority(), is(Priority.HIGH));
        }
    }

    @Nested
    class OptionalEnumValue {

        public interface ModelProxy {
            @Predicate("uri:status")
            Optional<Status> getStatus();
        }

        @Test
        void returnsOptionalWithValue() {
            var json = """
                    {
                        "@id": "uri:model-id",
                        "uri:status": { "@id": "http://example.org/status/INACTIVE" }
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getStatus(), is(Optional.of(Status.INACTIVE)));
        }

        @Test
        void returnsEmptyOptionalWhenMissing() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getStatus(), is(Optional.empty()));
        }
    }

    @Nested
    class EnumListValue {

        private final String model = """
                {
                    "@id": "uri:model-id",
                    "uri:statuses": [
                        { "@id": "http://example.org/status/ACTIVE" },
                        { "@id": "http://example.org/status/INACTIVE" }
                    ]
                }
                """;

        public interface ModelProxy {
            @Predicate("uri:statuses")
            List<Status> getStatuses();
        }

        @Test
        void returnsListOfEnums() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getStatuses(), containsInAnyOrder(Status.ACTIVE, Status.INACTIVE));
        }
    }

    @Nested
    class EnumWithOverride {

        public interface ModelProxy {
            @Predicate("uri:color")
            ColorWithOverride getColor();
        }

        @Test
        void resolvesNamespaceDerived() {
            var json = """
                    {
                        "@id": "uri:model-id",
                        "uri:color": { "@id": "http://example.org/color/RED" }
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getColor(), is(ColorWithOverride.RED));
        }

        @Test
        void resolvesOverridden() {
            var json = """
                    {
                        "@id": "uri:model-id",
                        "uri:color": { "@id": "http://example.org/custom-blue" }
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getColor(), is(ColorWithOverride.BLUE));
        }
    }

    @Nested
    class NullEnumValue {

        public interface ModelProxy {
            @Predicate("uri:status")
            Status getStatus();
        }

        @Test
        void returnsNullWhenPredicateMissing() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);
            assertThat(proxy.getStatus(), is(nullValue()));
        }
    }

    @Nested
    class EnumSetter {

        public interface MutableModelProxy {
            @Predicate("uri:status")
            Status getStatus();

            @Predicate("uri:status")
            void setStatus(Status status);

            @Predicate("uri:statuses")
            List<Status> getStatuses();

            @Predicate("uri:statuses")
            void setStatuses(List<Status> statuses);
        }

        @Test
        void setsEnumValue() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = mutableProxy(json, "uri:model-id", MutableModelProxy.class);
            proxy.setStatus(Status.ACTIVE);
            assertThat(proxy.getStatus(), is(Status.ACTIVE));
        }

        @Test
        void setsEnumToNull() {
            var json = """
                    {
                        "@id": "uri:model-id",
                        "uri:status": { "@id": "http://example.org/status/ACTIVE" }
                    }
                    """;
            var proxy = mutableProxy(json, "uri:model-id", MutableModelProxy.class);
            proxy.setStatus(null);
            assertThat(proxy.getStatus(), is(nullValue()));
        }

        @Test
        void setsEnumList() {
            var json = """
                    {
                        "@id": "uri:model-id"
                    }
                    """;
            var proxy = mutableProxy(json, "uri:model-id", MutableModelProxy.class);
            proxy.setStatuses(List.of(Status.ACTIVE, Status.INACTIVE));
            assertThat(proxy.getStatuses(), containsInAnyOrder(Status.ACTIVE, Status.INACTIVE));
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(String jsonLd, String id, Class<T> proxyClass) {
        var model = converter.toRdf4jModel(jsonLd);
        var reader = new RdfReader(model, SimpleValueFactory.getInstance().createIRI(id));
        return (T) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class[]{proxyClass},
                new RdfReaderInvocationHandler(reader, x -> x, proxyClass));
    }

    @SuppressWarnings("unchecked")
    private <T> T mutableProxy(String jsonLd, String id, Class<T> proxyClass) {
        var model = converter.toRdf4jModel(jsonLd);
        var reader = new MutableRdfReader(model, SimpleValueFactory.getInstance().createIRI(id));
        return (T) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class[]{proxyClass},
                new RdfReaderInvocationHandler(reader, x -> x, proxyClass));
    }
}
