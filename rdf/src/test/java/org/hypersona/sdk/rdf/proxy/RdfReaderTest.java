package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.ModelWithIdImpl;
import org.hypersona.sdk.rdf.context.Rdf;
import org.hypersona.sdk.rdf.exceptions.InvalidRdfProxyException;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Type;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.hypersona.sdk.rdf.ModelTestHelpers.modelBuilderWithId;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

class RdfProxyTest {
    private static final ValueFactory valueFactory = SimpleValueFactory.getInstance();
    private static final IRI TYPE = valueFactory.createIRI(Rdf.TYPE);

    private static final String PRED_FOO = "iri:foo";
    private static final String PRED_BAR = "iri:bar";

    @Nested
    class GetId {
        
        @Test
        void isIdResource() {
            var rdfProxy = new RdfProxy(null, valueFactory.createIRI("uri:id"));
            
            assertThat(rdfProxy.getId(), is(equalTo("uri:id")));
        }
        
        @Test
        void isNull_whenBNode() {
            var rdfProxy = new RdfProxy(null, valueFactory.createBNode());
            
            assertThat(rdfProxy.getId(), is(nullValue()));
        }
        
        @Test
        void isNull_whenIdResourceNull() {
            var rdfProxy = new RdfProxy(null, null);
            
            assertThat(rdfProxy.getId(), is(nullValue()));
        }
        
    }

    @Nested
    class GetType {
        
        @Test
        void isTypeOfRoot() {
            var rootid = valueFactory.createBNode();
            var subid = valueFactory.createBNode();
            
            var model = modelBuilderWithId(rootid)
                        .add(TYPE, "type-root-1")
                        .add(TYPE, "type-root-2")
                    .subject(subid)
                        .add(TYPE, "type-sub")
                    .build();
            var rdfProxy = new RdfProxy(model, rootid);
            
            assertThat(rdfProxy.getType(), contains("type-root-1", "type-root-2"));
        }
        
    }
    
    @Nested
    class HasStatements {
        
        @Test
        void true_whenModelHasStatements() {
            var model = modelBuilderWithId()
                    .add("test:predicate", "value")
                    .build();
            
            var rdfProxy = new RdfProxy(model, null);
            
            assertThat(rdfProxy.hasStatements(), is(true));
        }
        
        @Test
        void false_whenModelHasNoStatements() {
            var model = modelBuilderWithId().build();
            
            var rdfProxy = new RdfProxy(model, null);
            
            assertThat(rdfProxy.hasStatements(), is(false));
        }
        
    }
    
    @Nested
    class QueryStatements {
        
        @Nested
        class ByPredicate {
            
            @Test
            void getQuads_returnQuadMatchingPredicate() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(TYPE, "type-root-1")
                        .add(TYPE, "type-root-2")
                        .add("uri:other", "value")
                        .build();
                var rdfProxy = new RdfProxy(model, id);
                
                var result = rdfProxy.getQuads(Query.predicate(Rdf.TYPE));
                
                assertAll(
                        () -> assertThat(result, hasSize(2)),
                        () -> assertThat(result.getFirst().getString(), is(equalTo("type-root-1"))),
                        () -> assertThat(result.get(1).getString(), is(equalTo("type-root-2"))));
            }
            
            @Test
            void getQuad_returnsFirstMatchingQuad() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(TYPE, "type-root-1")
                        .add(TYPE, "type-root-2")
                        .build();
                var rdfProxy = new RdfProxy(model, id);
                
                var result = rdfProxy.getQuad(Query.predicate(Rdf.TYPE));
                
                assertAll(
                        () -> assertThat(result.isPresent(), is(true)),
                        () -> assertThat(result.get().getString(), is(equalTo("type-root-1"))));
            }
            
            @Test
            void getQuad_returnsEmptyWhenNoMatches() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(TYPE, "type-root-1")
                        .add(TYPE, "type-root-2")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var result = rdfProxy.getQuad(Query.predicate("uri:missing"));
                
                assertThat(result.isEmpty(), is(true));
            }
        }
        
        @Nested
        class ByPredicateAndObjectIri {
            
            @Test
            void getQuad_returnsQuadMatchingPredicateAndObject() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(TYPE, valueFactory.createIRI("iri:type-root-1"))
                        .add(TYPE, valueFactory.createIRI("iri:type-root-2"))
                        .build();
                var rdfProxy = new RdfProxy(model, id);
                
                var result = rdfProxy.getQuad(Query.predicateAndObjectIri(Rdf.TYPE, "iri:type-root-2"));
                
                assertAll(
                        () -> assertThat(result.isPresent(), is(true)),
                        () -> assertThat(result.get().getString(), is(equalTo("iri:type-root-2"))));
            }
            
        }
        
        @Nested
        class BySubjectAndPredicate {
            
            @Test
            void getQuad() {
                var id1 = valueFactory.createIRI("id:1");
                var id2 = valueFactory.createIRI("id:2");
                var model = new ModelBuilder()
                        .subject(id1).add(TYPE, valueFactory.createIRI("iri:type-1"))
                        .subject(id2).add(TYPE, valueFactory.createIRI("iri:type-2"))
                        .subject(id2).add(valueFactory.createIRI("iri:predicate"), "value")
                        .build();
                var rdfProxy = new RdfProxy(model, id1);
                
                var result = rdfProxy.getQuad(Query.subjectAndPredicate(id2.stringValue(), "iri:predicate"));
                
                assertAll(
                        () -> assertThat(result.isPresent(), is(true)),
                        () -> assertThat(result.get().getString(), is(equalTo("value"))));
            }
            
        }
    }
    
    @Nested
    class HasQuads {
        private RdfProxy rdfProxy;

        @BeforeEach
        void setup() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("iri:type-root-1"))
                    .add(TYPE, valueFactory.createIRI("iri:type-root-2"))
                    .add("uri:other", "value")
                    .build();
            rdfProxy = new RdfProxy(model, id);
        }
        
        @Test
        void true_ifHasResultsForQuery() {
            var result = rdfProxy.hasQuads(Query.predicateAndObjectIri(Rdf.TYPE, "iri:type-root-1"));
            
            assertThat(result, is(true));
        }
        
        @Test
        void false_ifHasNoResultsForQuery() {
            var result = rdfProxy.hasQuads(Query.predicateAndObjectIri(Rdf.TYPE, "iri:type-root-3"));
            
            assertThat(result, is(false));
        }
    }
    
    @Nested
    class As {
        
        @Type("iri:type")
        public interface ModelProxy {

            @Predicate("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
            String getType();
            
        }
        
        @Test
        void createsProxyFromReader() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("iri:type"))
                    .build();
            var rdfProxy = new RdfProxy(model, id);
            
            var proxy = rdfProxy.as(ModelProxy.class);
            
            assertAll(
                    () -> assertThat(proxy, is(not(nullValue()))),
                    () -> assertThat(proxy.getType(), is(equalTo("iri:type"))));
        }
        
        @Test
        void throwsException_whenTypeDoesNotMatch() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("other:type"))
                    .build();
            var rdfProxy = new RdfProxy(model, id);
            
            assertThrows(IllegalArgumentException.class, 
                         () -> rdfProxy.as(ModelProxy.class));
        }
        
        @Test
        void throwsException_whenTypeMissing() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .build();
            var rdfProxy = new RdfProxy(model, id);
            
            assertThrows(IllegalArgumentException.class, 
                         () -> rdfProxy.as(ModelProxy.class));
        }
        
        @Test
        void supportsDynamicTypes() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("resolved:type"))
                    .build();
            var rdfProxy = new RdfProxy(model, id);
            
            var proxy = rdfProxy.as(ModelProxy.class, x -> "resolved:type");
            
            assertThat(proxy, is(not(nullValue())));
        }
        
        @Test
        void throwsException_whenDynamicTypeMissing() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .build();
            var rdfProxy = new RdfProxy(model, id);
            
            assertThrows(IllegalArgumentException.class, 
                         () -> rdfProxy.as(ModelProxy.class, x -> "resolved:type"));
        }
        
        @Test
        void throwsException_whenDynamicTypeDoesNotMatch() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("other:type"))
                    .build();
            var rdfProxy = new RdfProxy(model, id);
            
            assertThrows(IllegalArgumentException.class, 
                         () -> rdfProxy.as(ModelProxy.class, x -> "resolved:type"));
        }

        @Test
        void mapsDynamicPredicates() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("iri:type"))
                    .add("resolved:pred", "test value")
                    .build();
            var rdfProxy = new RdfProxy(model, id);
            // The resolver is able to convert an annotated value into the actual predicate IRI
            DynamicResolver resolver = t -> switch(t) {
            	case "iri:type" -> "iri:type";
            	case "http://www.w3.org/1999/02/22-rdf-syntax-ns#type" -> "resolved:pred";
            	default -> null;
            };
            
            var proxy = rdfProxy.as(ModelProxy.class, resolver);

            assertThat(proxy.getType(), is(equalTo("test value")));
        }
    }

    @Nested
    class AsStream {

        private static final IRI NAME = valueFactory.createIRI("iri:name");

        @Type("iri:Person")
        public interface PersonProxy {

            @Predicate("iri:name")
            String getName();

            @Predicate("iri:address")
            AddressProxy getAddress();
        }

        @org.hypersona.sdk.rdf.annotation.Rdf
        public interface AddressProxy {

            @Predicate("iri:city")
            String getCity();
        }

        @org.hypersona.sdk.rdf.annotation.Rdf
        public interface UntypedProxy {

            @Predicate("iri:name")
            String getName();
        }

        @Test
        void returnsProxyPerSubjectOfType() {
            var p1 = valueFactory.createIRI("id:p1");
            var p2 = valueFactory.createIRI("id:p2");
            var model = new ModelBuilder()
                    .subject(p1).add(TYPE, valueFactory.createIRI("iri:Person")).add(NAME, "Alice")
                    .subject(p2).add(TYPE, valueFactory.createIRI("iri:Person")).add(NAME, "Bob")
                    .build();
            var rdfProxy = new RdfProxy(model, null);

            var names = rdfProxy.asStream(PersonProxy.class)
                    .map(PersonProxy::getName)
                    .toList();

            assertThat(names, containsInAnyOrder("Alice", "Bob"));
        }

        @Test
        void returnsOnlySubjectsMatchingType() {
            var person = valueFactory.createIRI("id:person");
            var other = valueFactory.createIRI("id:other");
            var model = new ModelBuilder()
                    .subject(person).add(TYPE, valueFactory.createIRI("iri:Person")).add(NAME, "Alice")
                    .subject(other).add(TYPE, valueFactory.createIRI("iri:Company")).add(NAME, "Acme")
                    .build();
            var rdfProxy = new RdfProxy(model, null);

            var names = rdfProxy.asStream(PersonProxy.class)
                    .map(PersonProxy::getName)
                    .toList();

            assertThat(names, contains("Alice"));
        }

        @Test
        void returnsSingleElementForSingleInstance() {
            var person = valueFactory.createIRI("id:person");
            var model = new ModelBuilder()
                    .subject(person).add(TYPE, valueFactory.createIRI("iri:Person")).add(NAME, "Alice")
                    .build();
            var rdfProxy = new RdfProxy(model, null);

            var people = rdfProxy.asStream(PersonProxy.class).toList();

            assertThat(people, hasSize(1));
            assertThat(people.getFirst().getName(), is(equalTo("Alice")));
        }

        @Test
        void returnsEmptyStreamWhenNoMatchingSubjects() {
            var other = valueFactory.createIRI("id:other");
            var model = new ModelBuilder()
                    .subject(other).add(TYPE, valueFactory.createIRI("iri:Company")).add(NAME, "Acme")
                    .build();
            var rdfProxy = new RdfProxy(model, null);

            var people = rdfProxy.asStream(PersonProxy.class).toList();

            assertThat(people, is(empty()));
        }

        @Test
        void throwsWhenInterfaceHasNoTypeAnnotation() {
            var model = new ModelBuilder()
                    .subject(valueFactory.createIRI("id:p1")).add(NAME, "Alice")
                    .build();
            var rdfProxy = new RdfProxy(model, null);

            var ex = assertThrows(IllegalArgumentException.class,
                    () -> rdfProxy.asStream(UntypedProxy.class).toList());
            assertThat(ex.getMessage(), containsString("@Type"));
        }

        @Test
        void resolvesNestedNodesInEachInstanceSubModel() {
            var p1 = valueFactory.createIRI("id:p1");
            var p2 = valueFactory.createIRI("id:p2");
            var addr1 = valueFactory.createBNode();
            var addr2 = valueFactory.createBNode();
            var model = new ModelBuilder()
                    .subject(p1).add(TYPE, valueFactory.createIRI("iri:Person")).add(NAME, "Alice")
                        .add(valueFactory.createIRI("iri:address"), addr1)
                    .subject(p2).add(TYPE, valueFactory.createIRI("iri:Person")).add(NAME, "Bob")
                        .add(valueFactory.createIRI("iri:address"), addr2)
                    .subject(addr1).add(valueFactory.createIRI("iri:city"), "Brussels")
                    .subject(addr2).add(valueFactory.createIRI("iri:city"), "Ghent")
                    .build();
            var rdfProxy = new RdfProxy(model, null);

            var cityByName = rdfProxy.asStream(PersonProxy.class)
                    .collect(java.util.stream.Collectors.toMap(PersonProxy::getName, p -> p.getAddress().getCity()));

            assertThat(cityByName.get("Alice"), is(equalTo("Brussels")));
            assertThat(cityByName.get("Bob"), is(equalTo("Ghent")));
        }
    }

    @Nested
    class AsOptional {

        @Type("iri:type")
        public interface ModelProxy {

            @Predicate("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
            String getType();

        }

        @Test
        void createsOptionalProxyFromReader() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("iri:type"))
                    .build();
            var rdfProxy = new RdfProxy(model, id);

            var proxy = rdfProxy.asOptional(ModelProxy.class);

            assertNotNull(proxy);
            assertTrue(proxy.isPresent());
            assertEquals("iri:type", proxy.get().getType());
        }

        @Test
        void isEmpty_whenTypeDoesNotMatch() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("other:type"))
                    .build();
            var rdfProxy = new RdfProxy(model, id);

            var proxy = rdfProxy.asOptional(ModelProxy.class);

            assertNotNull(proxy);
            assertTrue(proxy.isEmpty());
        }

        @Test
        void isEmpty_whenTypeMissing() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .build();
            var rdfProxy = new RdfProxy(model, id);

            var proxy = rdfProxy.asOptional(ModelProxy.class);

            assertNotNull(proxy);
            assertTrue(proxy.isEmpty());
        }

        @Test
        void supportsDynamicTypes() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("resolved:type"))
                    .build();
            var rdfProxy = new RdfProxy(model, id);

            var proxy = rdfProxy.asOptional(ModelProxy.class, x -> "resolved:type");

            assertNotNull(proxy);
            assertTrue(proxy.isPresent());
        }

        @Test
        void isEmpty_whenDynamicTypeMissing() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .build();
            var rdfProxy = new RdfProxy(model, id);

            var proxy = rdfProxy.asOptional(ModelProxy.class, x -> "resolved:type");

            assertNotNull(proxy);
            assertTrue(proxy.isEmpty());
        }

        @Test
        void isEmpty_whenDynamicTypeDoesNotMatch() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("other:type"))
                    .build();
            var rdfProxy = new RdfProxy(model, id);

            var proxy = rdfProxy.asOptional(ModelProxy.class, x -> "resolved:type");

            assertNotNull(proxy);
            assertTrue(proxy.isEmpty());
        }

        @Test
        void mapsDynamicPredicates() {
            var id = valueFactory.createBNode();
            var model = modelBuilderWithId(id)
                    .add(TYPE, valueFactory.createIRI("iri:type"))
                    .add("resolved:pred", "test value")
                    .build();
            var rdfProxy = new RdfProxy(model, id);
            // The resolver is able to convert an annotated value into the actual predicate IRI
            DynamicResolver resolver = t -> switch(t) {
                case "iri:type" -> "iri:type";
                case "http://www.w3.org/1999/02/22-rdf-syntax-ns#type" -> "resolved:pred";
                default -> null;
            };

            var proxy = rdfProxy.asOptional(ModelProxy.class, resolver);

            assertNotNull(proxy);
            assertTrue(proxy.isPresent());
            assertEquals("test value", proxy.get().getType());
        }
    }

    @Nested
    class Validate {

        @Nested
        class Strings {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                String foo();
            }

            @Test
            void validIfValueIsString() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals("bar", proxy.foo());
            }

            @Test
            void validIfValueIsDateTimeFormattedString() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "2023-07-01T22:00:00.000Z")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals("2023-07-01T22:00:00.000Z", proxy.foo());
            }

            @Test
            void validIfValueIsInteger() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals("123", proxy.foo());
            }

            @Test
            void validIfValueIsBoolean() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, true)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals("true", proxy.foo());
            }

            @Test
            void invalidIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void invalidIfPredicateHasMultipleValues() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .add(PRED_FOO, "baz")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }
        }

        @Nested
        class Ints {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                int foo();
            }

            @Test
            void invalidIfValueIsString() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void validIfValueIsDateTimeFormattedString() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "2023-07-01T22:00:00.000Z")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void validIfValueIsInteger() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals(123, proxy.foo());
            }

            @Test
            void invalidIfValueIsBoolean() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, true)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void invalidIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void invalidIfPredicateHasMultipleValues() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .add(PRED_FOO, 456)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }
        }

        @Nested
        class DateTimes {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                OffsetDateTime foo();
            }

            @Test
            void validIfValueIsNonDateTimeString() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void validIfValueIsDateTimeFormattedString() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "2023-07-01T22:00:00.000Z")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals(OffsetDateTime.parse("2023-07-01T22:00:00.000Z"), proxy.foo());
            }

            @Test
            void validIfValueIsInteger() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void validIfValueIsBoolean() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, true)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void invalidIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void invalidIfPredicateHasMultipleValues() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, true)
                        .add(PRED_FOO, false)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }
        }

        @Nested
        class Booleans {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                Boolean foo();
            }

            @Test
            void validIfValueIsTrue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, true)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertTrue(proxy.foo());
            }

            @Test
            void validIfValueIsFalse() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, false)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertFalse(proxy.foo());
            }

            @Test
            void invalidIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void invalidIfPredicateHasMultipleValues() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, true)
                        .add(PRED_FOO, false)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }
        }

        @Nested
        class OptionalBooleans {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                Optional<Boolean> foo();
            }

            @Test
            void validIfPredicateHasValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, true)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                var opt = proxy.foo();
                assertTrue(opt.isPresent());
                assertEquals(true, opt.get());
            }

            @Test
            void validIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertFalse(proxy.foo().isPresent());
            }
        }

        @Nested
        class OptionalStrings {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                Optional<String> foo();
            }

            @Test
            void validIfPredicateHasValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                var opt = proxy.foo();
                assertTrue(opt.isPresent());
                assertEquals("bar", opt.get());
            }

            @Test
            void validIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertFalse(proxy.foo().isPresent());
            }
        }

        @Nested
        class OptionalInts {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                Optional<Integer> foo();
            }

            @Test
            void validIfPredicateHasValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                var opt = proxy.foo();
                assertTrue(opt.isPresent());
                assertEquals(123, opt.get());
            }

            @Test
            void invalidIfPredicateHasValueOfIncompatibleType() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void validIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertFalse(proxy.foo().isPresent());
            }
        }

        @Nested
        class OptionalDateTimes {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                Optional<OffsetDateTime> foo();
            }

            @Test
            void validIfPredicateHasValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "2023-07-01T22:00:00.000Z")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                var opt = proxy.foo();
                assertTrue(opt.isPresent());
                assertEquals(OffsetDateTime.parse("2023-07-01T22:00:00.000Z"), opt.get());
            }

            @Test
            void invalidIfPredicateHasValueOfIncompatibleType() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void validIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertFalse(proxy.foo().isPresent());
            }
        }

        @Nested
        class Lists {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                List<String> foo();
            }

            @Test
            void validIfPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals(List.of(), proxy.foo());
            }

            @Test
            void validIfPredicateHasOneValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals(List.of("bar"), proxy.foo());
            }

            @Test
            void validIfPredicateHasMultipleValues() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, "bar")
                        .add(PRED_FOO, "baz")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals(List.of("bar", "baz"), proxy.foo());
            }
        }

        @Nested
        class SubProxies {

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxy {

                void validate();

                @Predicate(PRED_FOO)
                int foo();

                @Predicate("iri:sub")
                SubModelProxy sub();
            }

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxyWithSubProxyList {

                void validate();

                @Predicate(PRED_FOO)
                int foo();

                @Predicate("iri:sub")
                List<SubModelProxy> subs();
            }

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface SubModelProxy {

                void validate();

                @Predicate(PRED_BAR)
                int bar();
            }

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface ModelProxyWithSubModelProxyWithoutValidate {

                void validate();

                @Predicate(PRED_FOO)
                int foo();

                @Predicate("iri:sub")
                SubModelProxyWithoutValidate sub();
            }

            @org.hypersona.sdk.rdf.annotation.Rdf
            public interface SubModelProxyWithoutValidate {

                @Predicate(PRED_BAR)
                int bar();
            }

            @Test
            void validIfNestedReaderIsValid() {
                var id = valueFactory.createBNode();
                var subId = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .add("iri:sub", subId)
                        .subject(subId)
                        .add(PRED_BAR, 456)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals(123, proxy.foo());
                assertNotNull(proxy.sub());
                assertEquals(456, proxy.sub().bar());
            }

            @Test
            void invalidIfNestedReaderPredicateHasNoValue() {
                var id = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void invalidIfNestedReaderIsInvalid() {
                var id = valueFactory.createBNode();
                var subId = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .add("iri:sub", subId)
                        .subject(subId)
                        .add(PRED_BAR, "invalid")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxy.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void validIfMultipleNestedReadersAreValid() {
                var id = valueFactory.createBNode();
                var subId1 = valueFactory.createBNode();
                var subId2 = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .add("iri:sub", subId1)
                        .add("iri:sub", subId2)
                        .subject(subId1)
                        .add(PRED_BAR, 456)
                        .subject(subId2)
                        .add(PRED_BAR, 789)
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxyWithSubProxyList.class);

                assertDoesNotThrow(proxy::validate);
                assertEquals(123, proxy.foo());
                var subs = proxy.subs();
                assertNotNull(subs);
                assertEquals(2, subs.size());
                assertEquals(456, subs.get(0).bar());
                assertEquals(789, subs.get(1).bar());
            }

            @Test
            void invalidIfAtLeastOneOfMultipleNestedReadersIsInvalid() {
                var id = valueFactory.createBNode();
                var subId1 = valueFactory.createBNode();
                var subId2 = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .add("iri:sub", subId1)
                        .add("iri:sub", subId2)
                        .subject(subId1)
                        .add(PRED_BAR, 456)
                        .subject(subId2)
                        .add(PRED_BAR, "invalid")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxyWithSubProxyList.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
            }

            @Test
            void throwsIfNestedReaderHasUnparseableFieldEvenWithoutValidateMethod() {
                // collectValidation now always recurses into @Rdf sub-proxies, regardless of
                // whether the sub-interface declares validate() / validationResult().
                var id = valueFactory.createBNode();
                var subId = valueFactory.createBNode();
                var model = modelBuilderWithId(id)
                        .add(PRED_FOO, 123)
                        .add("iri:sub", subId)
                        .subject(subId)
                        .add(PRED_BAR, "invalid")
                        .build();
                var rdfProxy = new RdfProxy(model, id);

                var proxy = rdfProxy.as(ModelProxyWithSubModelProxyWithoutValidate.class);

                assertThrows(InvalidRdfProxyException.class, proxy::validate);
                assertEquals(123, proxy.foo());
                assertNotNull(proxy.sub());
            }
        }
    }

    @Nested
    class SubModelReaderById {

        @Test
        void createsSubModelReaderByStringId() {
            var id = valueFactory.createIRI("id:root");
            var subId = valueFactory.createIRI("id:sub");
            var model = new ModelBuilder()
                    .subject(id).add(valueFactory.createIRI(PRED_FOO), subId)
                    .subject(subId).add(valueFactory.createIRI(PRED_BAR), "value")
                    .build();
            var rdfProxy = new RdfProxy(model, id);

            var subReader = rdfProxy.subModelReaderById("id:sub");

            assertThat(subReader, is(not(nullValue())));
            assertThat(subReader.getIdResource(), is(equalTo(subId)));
        }

        @Test
        void handlesNullStringId() {
            var id = valueFactory.createIRI("id:root");
            var model = new ModelBuilder()
                    .subject(id).add(valueFactory.createIRI(PRED_FOO), "value")
                    .build();
            var rdfProxy = new RdfProxy(model, id);

            // null string id is passed to subModelReaderById(Resource) as null Resource
            assertThrows(IllegalStateException.class,
                    () -> rdfProxy.subModelReaderById((String) null));
        }
    }

    @Nested
    class Transform {

        @org.hypersona.sdk.rdf.annotation.Rdf
        public interface ModelAProxy extends RdfProxyAware {

            @Predicate(PRED_FOO)
            Integer foo();
        }

        @org.hypersona.sdk.rdf.annotation.Rdf
        public interface ModelBProxy {

            @Predicate(PRED_BAR)
            Integer bar();
        }

        @Test
        void transform_appliesModelTransformation() {
            var sourceId = valueFactory.createBNode();
            var sourceModel = modelBuilderWithId(sourceId)
                    .add(PRED_FOO, 4)
                    .build();
            var sourceProxy = new RdfProxy(sourceModel, sourceId)
                    .as(ModelAProxy.class);

            var destProxy = sourceProxy.getProxy().transform((model, id) -> {
                model.remove(id, valueFactory.createIRI(PRED_FOO), valueFactory.createLiteral(sourceProxy.foo()));
                model.add(id, valueFactory.createIRI(PRED_BAR), valueFactory.createLiteral(2 * sourceProxy.foo()));

                return new ModelWithIdImpl(model, id);
            }).as(ModelBProxy.class);

            assertInstanceOf(ModelBProxy.class, destProxy);
            assertEquals(8, destProxy.bar());
            assertEquals(4, sourceProxy.foo()); // the transformation shouldn't have mutated our source model
        }
    }
}
