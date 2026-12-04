package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hamcrest.BaseMatcher;
import org.hamcrest.Description;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Proxy;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

class RdfProxyInvocationHandlerTest {
    private JsonLdToRdfConverter converter = JsonLdHelper.getJsonLdToRdfConverter();
    
    @Nested
    class GetId {
        
        private String model = """
                {
                    "@id": "uri:model-id",
                    "uri:string": "string-value"
                }
                """;
        
        public interface ModelProxy {

            @Id
            String getIdString();

            @Id
            Resource getIdResource();

            @Id
            URI getIdUri();


            String getIdWithoutAnnotation();
        }

        private ModelProxy proxy;

        @BeforeEach
        void setup() {
            proxy = proxy(model, "uri:model-id", ModelProxy.class);
        }

        @Test
        void returnStringId() {
            assertThat(proxy.getIdString(), is(equalTo("uri:model-id")));
        }

        @Test
        void returnResourceId() {
            assertThat(proxy.getIdResource(), is(equalTo(SimpleValueFactory.getInstance().createIRI("uri:model-id"))));
        }

        @Test
        void returnUriId() {
            assertThat(proxy.getIdUri(), is(equalTo(URI.create("uri:model-id"))));
        }

        @Test
        void returnNullUriWhenSubjectIsBlankNode() {
            var vf = SimpleValueFactory.getInstance();
            var blankNode = vf.createBNode();
            var rdfProxy = new RdfProxy(new org.eclipse.rdf4j.model.util.ModelBuilder().build(), blankNode);
            var blankProxy = (ModelProxy) Proxy.newProxyInstance(
                    RdfProxyInvocationHandlerTest.class.getClassLoader(),
                    new Class[]{ModelProxy.class},
                    new RdfProxyInvocationHandler(rdfProxy, x -> x, ModelProxy.class));

            assertThat(blankProxy.getIdUri(), is(nullValue()));
        }

        @Test
        void throwsException_whenNotAnnotated() {
            assertThrows(IllegalStateException.class,
                         proxy::getIdWithoutAnnotation);
        }

    }
    
    @Nested
    class GetReader {
        
        private String model = """
                {
                    "@id": "uri:model-id",
                    "uri:string": "string-value"
                }
                """;
        
        public interface ModelProxy extends RdfProxyAware {

            @org.hypersona.sdk.rdf.annotation.RdfProxy
            String getProxyString();

        }

        private ModelProxy proxy;

        @BeforeEach
        void setup() {
            proxy = proxy(model, "uri:model-id", ModelProxy.class);
        }

        @Test
        void returnsProxyReader() {
            var rdfProxy = proxy.getProxy();

            assertThat(rdfProxy.getId(), is(equalTo("uri:model-id")));
        }

        @Test
        void throwsException_whenReturnTypeNotRdfProxy() {
            assertThrows(IllegalStateException.class,
                         proxy::getProxyString);
        }
        
    }
    
    @Nested
    class SimpleValues {
        private String model = """
                {
                    "@id": "uri:model-id",
                    "uri:date": "2023-01-16T10:30:00.000Z",
                    "uri:string": "string-value",
                    "uri:int": 5,
                    "uri:reader": {
                        "@id": "reader:id",
                        "@type": "type:value"
                    }
                }
                """;
        
        public interface ModelProxy {

            @Predicate("uri:date")
            OffsetDateTime getDate();
            
            @Predicate("uri:string")
            String getString();
            
            @Predicate("uri:int")
            int getInt();
            
            @Predicate("uri:int")
            Integer getIntObject();
            
            @Predicate("uri:string")
            Quad getStringQuad();
            
            @Predicate("uri:reader")
            RdfProxy getProxyValue();
            
            @Predicate("is:absent")
            String getAbsent();
            
            @Predicate("unknown:type")
            RdfProxyInvocationHandlerTest getUnknownType();
            
            String notAnnotated();
            
        }
        
        private ModelProxy proxy;
        
        @BeforeEach
        void setup() {
            proxy = proxy(model, "uri:model-id", ModelProxy.class);
        }
        
        @Test
        void getDate_fromModel() {
            assertThat(proxy.getDate(), is(equalTo(OffsetDateTime.parse("2023-01-16T10:30:00.000Z"))));
        }
        
        @Test
        void getString_fromModel() {
            assertThat(proxy.getString(), is(equalTo("string-value")));
        }
        
        @Test
        void getInt_fromModel() {
            assertThat(proxy.getInt(), is(equalTo(5)));
        }
        
        @Test
        void getIntObject_fromModel() {
            assertThat(proxy.getIntObject(), is(equalTo(5)));
        }
        
        @Test
        void getQuadValue_fromModel() {
            var quad = proxy.getStringQuad();
            
            assertAll(
                    () -> assertThat(quad.getSubject().stringValue(), is(equalTo("uri:model-id"))),
                    () -> assertThat(quad.getString(), is(equalTo("string-value"))));
        }
        
        @Test
        void getProxy_fromModel() {
            var rdfProxy = proxy.getProxyValue();

            assertAll(
                    () -> assertThat(rdfProxy.getId(), is(equalTo("reader:id"))),
                    () -> assertThat(rdfProxy.getType(), contains("type:value")));
        }
        
        @Test
        void isNull_whenNoValueForPredicate() {
            assertThat(proxy.getAbsent(), is(nullValue()));
        }
        
        @Test
        void throwsException_whenParsingUnknownType() {
            assertThrows(IllegalArgumentException.class, 
                         proxy::getUnknownType);
        }
        
        @Test
        void throwsException_whenNotAnnotated() {
            assertThrows(IllegalStateException.class, 
                         proxy::notAnnotated);
        }
        
    }
    
    @Nested
    class OptionalValue {

        public interface ModelProxy {
            
            @Predicate("uri:string")
            Optional<String> getString();

            @Predicate("uri:nested")
            Optional<NestedProxy> getNested();

            @Predicate("uri:nested-with-type")
            Optional<NestedProxyWithType> getNestedWithType();

        }

        @Rdf
        public interface NestedProxy {

            @Predicate("uri:string")
            String getString();
            
        }

        @Rdf
        @Type("uri:nested-type")
        public interface NestedProxyWithType {

            @Predicate("uri:string")
            String getString();

        }
        
        @Test
        void stringPresent_whenHasValue() {
            var proxy = proxy("""
                    {
                        "@id": "uri:model-id",
                        "uri:string": "value"
                    }
                    """, "uri:model-id", ModelProxy.class);
            
            assertAll(
                    () -> assertThat(proxy.getString().isPresent(), is(true)),
                    () -> assertThat(proxy.getString().get(), is(equalTo("value"))));
        }
        
        @Test
        void stringEmpty_whenHasNoValue() {
            var proxy = proxy("""
                    {
                        "@id": "uri:model-id"
                    }
                    """, "uri:model-id", ModelProxy.class);
            
            assertThat(proxy.getString().isPresent(), is(false));
        }
        
        @Test
        void proxyPresent_whenHasValue() {
            var proxy = proxy("""
                    {
                        "@id": "uri:model-id",
                        "uri:nested": {
                            "uri:string": "value"
                        }
                    }
                    """, "uri:model-id", ModelProxy.class);
            
            assertAll(
                    () -> assertThat(proxy.getNested().isPresent(), is(true)),
                    () -> assertThat(proxy.getNested().get().getString(), is(equalTo("value"))));
        }
        
        @Test
        void proxyEmpty_whenHasNoValue() {
            var proxy = proxy("""
                    {
                        "@id": "uri:model-id"
                    }
                    """, "uri:model-id", ModelProxy.class);

            assertThat(proxy.getNested().isPresent(), is(false));
        }

        @Test
        void proxyWithTypePresent_whenHasValue() {
            var proxy = proxy("""
                    {
                        "@id": "uri:model-id",
                        "uri:nested-with-type": {
                            "http://www.w3.org/1999/02/22-rdf-syntax-ns#type": "uri:nested-type",
                            "uri:string": "value"
                        }
                    }
                    """, "uri:model-id", ModelProxy.class);

            assertAll(
                    () -> assertThat(proxy.getNestedWithType().isPresent(), is(true)),
                    () -> assertThat(proxy.getNestedWithType().get().getString(), is(equalTo("value"))));
        }

        @ParameterizedTest
        @ValueSource(strings = {
                // A value without a type
                """
                {
                    "@id": "uri:model-id",
                    "uri:nested-with-type": {
                        "uri:string": "value"
                    }
                }
                """,
                // A value with another type
                """
                {
                    "@id": "uri:model-id",
                    "uri:nested-with-type": {
                        "http://www.w3.org/1999/02/22-rdf-syntax-ns#type": "uri:wrong-nested-type",
                        "uri:string": "value"
                    }
                }
                """,
                // No value
                """
                {
                    "@id": "uri:model-id"
                }
                """
        })
        void proxyWithTypeEmpty(String json) {
            var proxy = proxy(json, "uri:model-id", ModelProxy.class);

            assertThat(proxy.getNestedWithType().isPresent(), is(false));
        }
    }
    
    @Nested
    class ProxyValue {
        private String model = """
                {
                    "@id": "uri:model-id",
                    "uri:nested": {
                        "uri:string": "string-value"
                    }
                }
                """;
        

        public interface ModelProxy {

            @Predicate("uri:nested")
            NestedProxy getNested();
            
        }

        @Rdf
        public interface NestedProxy {

            @Predicate("uri:string")
            String getString();
            
        }
        
        @Test
        void createsProxy_forNestedValue() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            
            var nested = proxy.getNested();
            
            assertAll(
                    () -> assertThat(nested, is(not(nullValue()))),
                    () -> assertThat(nested.getString(), is(equalTo("string-value"))));
        }
    }
    
    @Nested
    class ProxyListValue {
        private String model = """
                {
                    "@id": "uri:model-id",
                    "uri:nested": [{
                        "uri:string": "string-1"
                    },{
                        "uri:string": "string-2"
                    },{
                        "uri:string": "string-3"
                    }]
                }
                """;
        

        public interface ModelProxy {

            @Predicate("uri:nested")
            List<NestedProxy> getNested();
            
        }

        @Rdf
        public interface NestedProxy {

            @Predicate("uri:string")
            String getString();
            
        }
        
        @Test
        void createsListOfProxies() {
            var proxy = proxy(model, "uri:model-id", ModelProxy.class);
            
            var nested = proxy.getNested();
            var strings = nested.stream()
                                .map(NestedProxy::getString)
                                .toList();
            
           assertAll(
                   () -> assertThat(nested, hasSize(3)),
                   () -> assertThat(strings, hasItems("string-1", "string-2", "string-3"))); 
        }
        
    }
    
    @Nested
    class SimpleListValues {
        private String model = """
                {
                    "@id": "uri:model-id",
                    "@type": ["uri:type-1", "uri:type-2", "uri:type-3" ],
                    "uri:reader": [
                        { "@id": "reader:1",
                          "@type": "uri:type" },
                        { "@id": "reader:2",
                          "@type": "uri:type" },
                        { "@id": "reader:3",
                          "@type": "uri:type" }
                    ]
                }
                """;
        
        public interface ModelProxy {

            @Predicate("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
            List<String> getTypes();

            @Predicate("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
            List<Quad> getTypesQuad();

            @Predicate("uri:reader")
            List<RdfProxy> getProxies();
            
            @Predicate("unknown:type")
            List<RdfProxyInvocationHandlerTest> getUnknownType();
            
        }
        
        private ModelProxy proxy;
        
        @BeforeEach
        void setup() {
            proxy = proxy(model, "uri:model-id", ModelProxy.class);
        }
        
        @Test
        void getStrings_fromModel() {
            assertThat(proxy.getTypes(), contains("uri:type-1", "uri:type-2", "uri:type-3"));
        }
        
        @Test
        void getQuads_fromModel() {
            assertThat(proxy.getTypesQuad(), contains(isQuad("uri:model-id", "uri:type-1"),
                                                      isQuad("uri:model-id", "uri:type-2"),
                                                      isQuad("uri:model-id", "uri:type-3")));
        }
        
        @Test
        void getProxies_fromModel() {
            var proxies = proxy.getProxies();

            assertAll(
                    () -> assertThat(proxies.size(), is(equalTo(3))),
                    () -> assertThat(proxies.get(0).getId(), is(equalTo("reader:1"))),
                    () -> assertThat(proxies.get(1).getId(), is(equalTo("reader:2"))),
                    () -> assertThat(proxies.get(2).getId(), is(equalTo("reader:3"))));
        }
        
        @Test
        void throwsException_whenParsingUnknownType() {
            assertThrows(IllegalArgumentException.class, 
                         proxy::getUnknownType);
        }
        
        private BaseMatcher<Quad> isQuad(String id, String value) {
            return new BaseMatcher<Quad>() {

                @Override
                public boolean matches(Object actual) {
                    if(actual instanceof Quad quad) {
                        return quad.getSubject().stringValue().equals(id) &&
                               quad.getString().equals(value);
                    }
                    return false;
                }

                @Override
                public void describeTo(Description description) {
                    // The test never prints this matcher.
                }
            };
        }
        
    }
    
    @Nested
    class ToString {
        
        private String model = """
                {
                    "@id": "uri:model-id",
                    "uri:string": "string-value"
                }
                """;
        
        public interface ModelProxy extends RdfProxyAware { }
        
        private ModelProxy proxy;
        
        @BeforeEach
        void setup() {
            proxy = proxy(model, "uri:model-id", ModelProxy.class);
        }
        
        @Test
        void returnsProxyReader() {
            var rdfProxy = proxy.getProxy();

            assertThat(proxy.toString(), is(equalTo(rdfProxy.toString())));
        }
        
    }

    @Nested
    class EqualsAndHashCode {

        @Rdf
        public interface ModelProxy {

            void validate();

            @Id
            String id();

            @Predicate("uri:string")
            String value();

            @Predicate("uri:reader")
            NestedModelProxy subModel();
        }

        @Rdf
        public interface NestedModelProxy {

            void validate();

            @Id
            String id();

            @Predicate("uri:string")
            String value();
        }

        @Rdf
        public interface ModelProxyWithSubProxyList {

            void validate();

            @Id
            String id();

            @Predicate("uri:string")
            String value();

            @Predicate("uri:reader")
            List<NestedModelProxy> subModels();
        }

        @Rdf
        public interface ModelProxyInheritor extends ModelProxy {

            void validate();

            @Id
            String id();

            @Predicate("uri:otherstring")
            String otherValue();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource
        void modelsAreEqual(String name, String a, String b) {
            assertObjectAndHashCodeEquals(proxy(a, "uri:model-id", ModelProxy.class),
                    proxy(b, "uri:model-id", ModelProxy.class));
        }

        static Stream<Arguments> modelsAreEqual() {
            return Stream.of(
                    Arguments.of("modelsAreEqual",
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo"
                            }
                            """,
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo"
                            }
                            """),
                    Arguments.of("bothModelsHaveMissingAttribute",
                            """
                            {
                                "@id": "uri:model-id"
                            }
                            """,
                            """
                            {
                                "@id": "uri:different-model-id"
                            }
                            """),
                    Arguments.of("nestedModelsAreEqual",
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo",
                                "uri:reader": {
                                    "@id": "reader:1",
                                    "uri:string": "bar"
                                }
                            }
                            """,
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo",
                                "uri:reader": {
                                    "@id": "reader:1",
                                    "uri:string": "bar"
                                }
                            }
                            """));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource
        void modelsAreNotEqual(String name, String a, String b) {
            assertObjectAndHashCodeNotEquals(proxy(a, "uri:model-id", ModelProxy.class),
                    proxy(b, "uri:model-id", ModelProxy.class));
        }

        static Stream<Arguments> modelsAreNotEqual() {
            return Stream.of(
                    Arguments.of("modelsHaveDifferentPredicateValue",
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo"
                            }
                            """,
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "bar"
                            }
                            """),
                    Arguments.of("modelsHaveDifferentId",
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo"
                            }
                            """,
                            """
                            {
                                "@id": "uri:different-model-id",
                                "uri:string": "foo"
                            }
                            """),
                    Arguments.of("modelAHasMissingAttribute",
                            """
                            {
                                "@id": "uri:model-id"
                            }
                            """,
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo"
                            }
                            """),
                    Arguments.of("modelBHasMissingAttribute",
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo"
                            }
                            """,
                            """
                            {
                                "@id": "uri:model-id"
                            }
                            """),
                    Arguments.of("nestedModelsHaveDifferentAttribute",
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo",
                                "uri:reader": {
                                    "@id": "reader:1",
                                    "uri:string": "bar"
                                }
                            }
                            """,
                            """
                            {
                                "@id": "uri:model-id",
                                "uri:string": "foo",
                                "uri:reader": {
                                    "@id": "reader:1",
                                    "uri:string": "different"
                                }
                            }
                            """));
        }

        @Test
        void nestedModelsHaveDifferentTypes() {
            var proxyA = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:reader": {
                        "@id": "reader:1",
                        "uri:string": "bar"
                    }
                }
                """, "uri:model-id", ModelProxy.class);
            var proxyB = proxy("""
                {
                    "@id": "reader:1",
                    "uri:string": "bar"
                }
                """, "reader:1", NestedModelProxy.class);

            assertObjectAndHashCodeNotEquals(proxyA, proxyB);
        }

        @Test
        void nestedModelListsAreEqual() {
            var proxyA = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:reader": [
                        {
                            "@id": "reader:1",
                            "uri:string": "bar"
                        },
                        {
                            "@id": "reader:2",
                            "uri:string": "baz"
                        }
                    ]
                }
                """, "uri:model-id", ModelProxyWithSubProxyList.class);
            var proxyB = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:reader": [
                        {
                            "@id": "reader:1",
                            "uri:string": "bar"
                        },
                        {
                            "@id": "reader:2",
                            "uri:string": "baz"
                        }
                    ]
                }
                """, "uri:model-id", ModelProxyWithSubProxyList.class);

            assertObjectAndHashCodeEquals(proxyA, proxyB);
        }

        @Test
        void nestedModelListsHaveDifferentItem() {
            var proxyA = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:reader": [
                        {
                            "@id": "reader:1",
                            "uri:string": "bar"
                        },
                        {
                            "@id": "reader:2",
                            "uri:string": "baz"
                        }
                    ]
                }
                """, "uri:model-id", ModelProxyWithSubProxyList.class);
            var proxyB = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:reader": [
                        {
                            "@id": "reader:1",
                            "uri:string": "bar"
                        },
                        {
                            "@id": "reader:2",
                            "uri:string": "different"
                        }
                    ]
                }
                """, "uri:model-id", ModelProxyWithSubProxyList.class);

            assertObjectAndHashCodeNotEquals(proxyA, proxyB);
        }

        @Test
        void nestedModelListsHaveDifferentSize() {
            var proxyA = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:reader": [
                        {
                            "@id": "reader:1",
                            "uri:string": "bar"
                        }
                    ]
                }
                """, "uri:model-id", ModelProxyWithSubProxyList.class);
            var proxyB = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:reader": [
                        {
                            "@id": "reader:1",
                            "uri:string": "bar"
                        },
                        {
                            "@id": "reader:2",
                            "uri:string": "baz"
                        }
                    ]
                }
                """, "uri:model-id", ModelProxyWithSubProxyList.class);

            assertObjectAndHashCodeNotEquals(proxyA, proxyB);
        }

        @Test
        void inheritedModels() {
            var proxyA = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:otherstring": "bar"
                }
                """, "uri:model-id", ModelProxy.class);
            var proxyB = proxy("""
                {
                    "@id": "uri:model-id",
                    "uri:string": "foo",
                    "uri:otherstring": "bar"
                }
                """, "uri:model-id", ModelProxyInheritor.class);

            assertObjectAndHashCodeNotEquals(proxyA, proxyB);
            assertObjectAndHashCodeNotEquals(proxyB, proxyA);
        }

        private void assertObjectAndHashCodeEquals(Object expectedObject, Object actualObject) {
            assertEquals(expectedObject, actualObject);
            assertEquals(expectedObject.hashCode(), actualObject.hashCode());
        }

        private void assertObjectAndHashCodeNotEquals(Object expectedObject, Object actualObject) {
            assertNotEquals(expectedObject, actualObject);
            assertNotEquals(expectedObject.hashCode(), actualObject.hashCode());
        }
    }

    @Nested
    class DefaultMethods {

        @Rdf
        public interface ProxyWithDefault {

            @Id
            String getId();

            @Predicate("uri:string")
            String getValue();

            default String label() {
                var v = getValue();
                return v != null ? v.toUpperCase() : "none";
            }
        }

        @Test
        void delegatesToDefaultMethod() {
            var p = proxy("""
                    {
                        "@id": "uri:model-id",
                        "uri:string": "hello"
                    }
                    """, "uri:model-id", ProxyWithDefault.class);

            assertThat(p.label(), is(equalTo("HELLO")));
        }

        @Test
        void defaultMethodHandlesNullFromProxy() {
            var p = proxy("""
                    {
                        "@id": "uri:model-id"
                    }
                    """, "uri:model-id", ProxyWithDefault.class);

            assertThat(p.label(), is(equalTo("none")));
        }
    }

    @Nested
    class GraphRefPredicate {

        @Rdf
        public interface CredentialProxy {

            @Id
            String getId();

            @Predicate(value = "https://w3id.org/security#proof", graph = true)
            ProofProxy getProof();

            @Predicate(value = "https://w3id.org/security#proof", graph = true)
            Optional<ProofProxy> getOptionalProof();
        }

        @Rdf
        public interface CredentialListProxy {

            @Predicate(value = "https://w3id.org/security#proof", graph = true)
            List<ProofProxy> getProofs();
        }

        @Rdf
        public interface CredentialRdfProxyProxy {

            @Predicate(value = "https://w3id.org/security#proof", graph = true)
            RdfProxy getProofReader();
        }

        @Rdf
        public interface ProofProxy {

            @Predicate("https://w3id.org/security#proofValue")
            String getProofValue();

            @Predicate("https://w3id.org/security#proofPurpose")
            String getProofPurpose();
        }

        @Test
        void resolvesProxyFromNamedGraph() {
            var vf = SimpleValueFactory.getInstance();
            var rootId = vf.createIRI("https://example.com/credential/1");
            var proofGraph = vf.createBNode();
            var proofId = vf.createBNode();
            var model = new org.eclipse.rdf4j.model.util.ModelBuilder()
                    .subject(rootId)
                    .add(vf.createIRI("https://w3id.org/security#proof"), proofGraph)
                    .namedGraph(proofGraph)
                    .subject(proofId)
                    .add("https://w3id.org/security#proofValue", "z58DAdFfa9")
                    .add("https://w3id.org/security#proofPurpose", "assertionMethod")
                    .build();

            var rdfProxy = new RdfProxy(model, rootId);
            var credential = rdfProxy.as(CredentialProxy.class);
            var proof = credential.getProof();

            assertAll(
                    () -> assertNotNull(proof),
                    () -> assertEquals("z58DAdFfa9", proof.getProofValue()),
                    () -> assertEquals("assertionMethod", proof.getProofPurpose()));
        }

        @Test
        void resolvesOptionalProxyFromNamedGraph() {
            var vf = SimpleValueFactory.getInstance();
            var rootId = vf.createIRI("https://example.com/credential/1");
            var proofGraph = vf.createBNode();
            var proofId = vf.createBNode();
            var model = new org.eclipse.rdf4j.model.util.ModelBuilder()
                    .subject(rootId)
                    .add(vf.createIRI("https://w3id.org/security#proof"), proofGraph)
                    .namedGraph(proofGraph)
                    .subject(proofId)
                    .add("https://w3id.org/security#proofValue", "z58DAdFfa9")
                    .add("https://w3id.org/security#proofPurpose", "assertionMethod")
                    .build();

            var rdfProxy = new RdfProxy(model, rootId);
            var credential = rdfProxy.as(CredentialProxy.class);
            var proof = credential.getOptionalProof();

            assertAll(
                    () -> assertTrue(proof.isPresent()),
                    () -> assertEquals("z58DAdFfa9", proof.get().getProofValue()));
        }

        @Test
        void resolvesListProxyFromNamedGraphs() {
            var vf = SimpleValueFactory.getInstance();
            var rootId = vf.createIRI("https://example.com/credential/1");
            var proofGraph1 = vf.createBNode();
            var proofGraph2 = vf.createBNode();
            var model = new org.eclipse.rdf4j.model.util.ModelBuilder()
                    .subject(rootId)
                    .add(vf.createIRI("https://w3id.org/security#proof"), proofGraph1)
                    .add(vf.createIRI("https://w3id.org/security#proof"), proofGraph2)
                    .namedGraph(proofGraph1)
                    .subject(vf.createBNode())
                    .add("https://w3id.org/security#proofValue", "value1")
                    .namedGraph(proofGraph2)
                    .subject(vf.createBNode())
                    .add("https://w3id.org/security#proofValue", "value2")
                    .build();

            var rdfProxy = new RdfProxy(model, rootId);
            var credential = rdfProxy.as(CredentialListProxy.class);
            var proofs = credential.getProofs();

            assertAll(
                    () -> assertEquals(2, proofs.size()),
                    () -> assertThat(proofs.stream().map(ProofProxy::getProofValue).toList(),
                            containsInAnyOrder("value1", "value2")));
        }

        @Test
        void resolvesRdfProxyFromNamedGraph() {
            var vf = SimpleValueFactory.getInstance();
            var rootId = vf.createIRI("https://example.com/credential/1");
            var proofGraph = vf.createBNode();
            var model = new org.eclipse.rdf4j.model.util.ModelBuilder()
                    .subject(rootId)
                    .add(vf.createIRI("https://w3id.org/security#proof"), proofGraph)
                    .namedGraph(proofGraph)
                    .subject(vf.createBNode())
                    .add("https://w3id.org/security#proofValue", "z58DAdFfa9")
                    .build();

            var rdfProxy = new RdfProxy(model, rootId);
            var credential = rdfProxy.as(CredentialRdfProxyProxy.class);
            var proofReader = credential.getProofReader();

            assertAll(
                    () -> assertNotNull(proofReader),
                    () -> assertTrue(proofReader.hasStatements()));
        }

        @Test
        void returnsEmptyOptionalWhenGraphNotPresent() {
            var vf = SimpleValueFactory.getInstance();
            var rootId = vf.createIRI("https://example.com/credential/1");
            var model = new org.eclipse.rdf4j.model.util.ModelBuilder()
                    .subject(rootId)
                    .add("https://w3id.org/security#issuer", "https://example.com/issuer")
                    .build();

            var rdfProxy = new RdfProxy(model, rootId);
            var credential = rdfProxy.as(CredentialProxy.class);

            assertAll(
                    () -> assertNull(credential.getProof()),
                    () -> assertTrue(credential.getOptionalProof().isEmpty()));
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(String jsonLd, String id, Class<T> proxyClass) {
        var model = converter.toRdf4jModel(jsonLd);
        var rdfProxy = new RdfProxy(model, SimpleValueFactory.getInstance().createIRI(id));
        return (T) Proxy.newProxyInstance(RdfProxyInvocationHandlerTest.class.getClassLoader(),
                                          new Class[] { proxyClass },
                                          new RdfProxyInvocationHandler(rdfProxy, x -> x, proxyClass));
    }
}
