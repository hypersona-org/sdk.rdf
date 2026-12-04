package org.hypersona.sdk.rdf.builder;

import org.hypersona.sdk.rdf.context.Rdf;
import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hamcrest.BaseMatcher;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertAll;

class Rdf4jRdfBuilderTest {
    private ValueFactory vf = SimpleValueFactory.getInstance();

    @Nested
    class Constructor {
    
        @Nested
        class NoArgsConstructor {
            
            @Test
            void createsModelWithBlankNodeId() {
                var builder = new Rdf4jRdfBuilder();
                
                var result = builder.build();
                
                var id = result.getIdResource();
                assertThat(id.isBNode(), is(true));
            }
            
        }
    
        @Nested
        class StringArgsConstructor {
            
            @Test
            void createsModelWithIRIId() {
                var builder = new Rdf4jRdfBuilder("uri:id");
                
                var result = builder.build();
                
                var id = result.getIdResource();
                assertThat(id.isIRI(), is(true));
            }
            
        }
    
    }
    
    @Nested
    class ValueMethod {
        
        @Test
        void addsValue() {
            var builder = new Rdf4jRdfBuilder();
            builder.value("uri:pred", "value");
            
            var result = builder.build();
            
            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);
            
            assertAll(
                    () -> assertThat(statements, hasSize(1)),
                    () -> assertThat(statements, hasItem(statementWithStringValue(value -> value.equals("value")))));
        }
        
        @Test
        void addsNothing_ifValueNull() {
            var builder = new Rdf4jRdfBuilder();
            builder.value("uri:pred", null);
            
            var result = builder.build();
            
            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);
            
            assertThat(statements, hasSize(0));
        }
        
    }
    
    @Nested
    class Iri {
        
        @Test
        void addsStatementWithIriValue() {
            var builder = new Rdf4jRdfBuilder();
            builder.iri("uri:pred", "uri:value");
            
            var result = builder.build();
            
            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);
            
            assertAll(
                    () -> assertThat(statements, hasSize(1)),
                    () -> assertThat(statements, hasItem(statementWithValue(Value::isIRI))),
                    () -> assertThat(statements, hasItem(statementWithStringValue(value -> value.equals("uri:value")))));
        }
        
        @Test
        void addsNothing_ifValueNull() {
            var builder = new Rdf4jRdfBuilder();
            builder.iri("uri:pred", null);
            
            var result = builder.build();
            
            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);
            
            assertThat(statements, hasSize(0));
        }
        
    }
    
    @Nested
    class Type {
        
        @Test
        void addsTypeStatements() {
            var builder = new Rdf4jRdfBuilder();
            builder.type("uri:type-1",
                         "uri:type-2",
                         "uri:type-3");

            var result = builder.build();

            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI(Rdf.TYPE), null);

            assertAll(
                    () -> assertThat(statements, hasSize(3)),
                    () -> assertThat(statements.stream().allMatch(stat -> stat.getObject().isIRI()), is(true)),
                    () -> assertThat(statements, hasItems(statementWithStringValue(value -> value.equals("uri:type-1")),
                                                          statementWithStringValue(value -> value.equals("uri:type-2")),
                                                          statementWithStringValue(value -> value.equals("uri:type-3")))));
        }
        
        @Test
        void addsNothing_ifValueNull() {
            var builder = new Rdf4jRdfBuilder();
            builder.type(new String[] { null });
            
            var result = builder.build();

            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI(Rdf.TYPE), null);
            
            assertThat(statements, hasSize(0));
        }
        
    }
    
    @Nested
    class LiteralMethod {
        
        @Test
        void addsStatementWithLang() {
            var builder = new Rdf4jRdfBuilder();
            builder.literal("uri:pred", Literal.lang("value", "nl"));
            
            var result = builder.build();
            
            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);
            
            assertAll(
                    () -> assertThat(statements, hasSize(1)),
                    () -> assertThat(statements, hasItem(statementWithValue(Value::isLiteral))),
                    () -> assertThat(statements, hasItem(statementWithLiteral(value -> value.getLanguage().get().equals("nl")))),
                    () -> assertThat(statements, hasItem(statementWithStringValue(value -> value.equals("value")))));
        }
        
        
        @Test
        void addsStatementWithDatatype() {
            var builder = new Rdf4jRdfBuilder();
            builder.literal("uri:pred", Literal.datatype("value", "uri:type"));
            
            var result = builder.build();
            
            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);

            assertAll(
                    () -> assertThat(statements, hasSize(1)),
                    () -> assertThat(statements, hasItem(statementWithValue(Value::isLiteral))),
                    () -> assertThat(statements, hasItem(statementWithLiteral(value -> value.getDatatype().stringValue().equals("uri:type")))),
                    () -> assertThat(statements, hasItem(statementWithStringValue(value -> value.equals("value")))));
        }
        
        @Test
        void addsNothing_ifValueNull() {
            var builder = new Rdf4jRdfBuilder();
            builder.literal("uri:pred", null);
            
            var result = builder.build();
            
            var statements = result.getModel()
                                   .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);
            
            assertThat(statements, hasSize(0));
        }
        
    }
    
    @Nested
    class Node {
        
        @Nested
        class BlankNode {
            
            @Test
            void createsBlankNodeForPredicate() {
                var builder = new Rdf4jRdfBuilder();
                builder.node("uri:pred");

                var result = builder.build();
                
                var statements = result.getModel()
                                       .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);

                assertAll(
                        () -> assertThat(statements, hasSize(1)),
                        () -> assertThat(statements, hasItem(statementWithValue(Value::isBNode))));
            }
            
            @Test
            void nodeMethodsAddPredicatesToNodeSubject() {
                var builder = new Rdf4jRdfBuilder();
                var node = builder.node("uri:pred");
                node.value("uri:node-pred", "value");

                var result = builder.build();
                
                var nodeId = getResourceValueForPredicate(result.getModel(), result.getIdResource(), "uri:pred");
                var statements = result.getModel()
                                       .filter(nodeId, vf.createIRI("uri:node-pred"), null);
                
                assertAll(
                        () -> assertThat(statements, hasSize(1)),
                        () -> assertThat(statements, hasItem(statementWithStringValue(value -> value.equals("value")))));
            }
            
        }
        
        @Nested
        class IriNode {
            
            @Test
            void createsIriNodeForPredicate() {
                var builder = new Rdf4jRdfBuilder();
                builder.node("iri:id", "uri:pred");

                var result = builder.build();
                
                var statements = result.getModel()
                                       .filter(result.getIdResource(), vf.createIRI("uri:pred"), null);

                assertAll(
                        () -> assertThat(statements, hasSize(1)),
                        () -> assertThat(statements, hasItem(statementWithValue(Value::isIRI))),
                        () -> assertThat(statements, hasItem(statementWithStringValue(value -> value.equals("iri:id")))));
            }
            
            @Test
            void nodeMethodsAddPredicatesToNodeSubject() {
                var builder = new Rdf4jRdfBuilder();
                var node = builder.node("iri:id", "uri:pred");
                node.value("uri:node-pred", "value");

                var result = builder.build();
                
                var nodeId = vf.createIRI("iri:id");
                var statements = result.getModel()
                                       .filter(nodeId, vf.createIRI("uri:node-pred"), null);
                
                assertAll(
                        () -> assertThat(statements, hasSize(1)),
                        () -> assertThat(statements, hasItem(statementWithStringValue(value -> value.equals("value")))));
            }
            
        }
        
        @Nested
        class NestedNodes {
            
            @Test
            void creatingNodeFromNode_addsAnotherLevel() {
                var builder = new Rdf4jRdfBuilder();
                var level1node = builder.node("uri:level-1");
                var level2node = level1node.node("uri:level-2");
                level2node.value("uri:pred", "value");

                var result = builder.build();

                var level1Id = getResourceValueForPredicate(result.getModel(), result.getIdResource(), "uri:level-1");
                var level1 = result.getModel()
                                   .filter(level1Id, null, null);

                assertThat(level1, hasSize(1));

                var level2Id = getResourceValueForPredicate(level1, level1Id, "uri:level-2");
                var level2 = result.getModel()
                                   .filter(level2Id, null, null);

                assertAll(
                        () -> assertThat(level2, hasSize(1)),
                        () -> assertThat(level2, hasItem(statementWithStringValue(value -> value.equals("value")))));
            }
            
        }
        
    }
    
    private Resource getResourceValueForPredicate(Model model, Resource id, String predicate) {
        return model.filter(id, vf.createIRI(predicate), null)
                    .stream()
                    .map(Statement::getObject)
                    .map(BNode.class::cast)
                    .findFirst()
                    .get();
    }
    
    private Matcher<Statement> hasStatement(Predicate<Statement> test) {
        return new BaseMatcher<Statement>() {

            @Override
            public boolean matches(Object actual) {
                if(actual instanceof Statement statement) {
                    return test.test(statement);
                }
                return false;
            }

            @Override
            public void describeTo(Description description) {
                // The test never prints this matcher.
            }
        };
    }
    
    private Matcher<Statement> statementWithValue(Predicate<Value> test) {
        return hasStatement(stat -> test.test(stat.getObject()));
    }
    
    private Matcher<Statement> statementWithLiteral(Predicate<org.eclipse.rdf4j.model.Literal> test) {
        return hasStatement(stat -> test.test((org.eclipse.rdf4j.model.Literal)stat.getObject()));
    }
    
    private Matcher<Statement> statementWithStringValue(Predicate<String> test) {
        return statementWithValue(value -> test.test(value.stringValue()));
    }
}
