package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.context.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Type;
import org.eclipse.rdf4j.model.BNode;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hypersona.sdk.rdf.ModelAssert.assertThatModel;

class RdfProxyCreateTest {

    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();
    private static final String RDF_TYPE = Rdf.TYPE;

    // --- Test interfaces ---

    @org.hypersona.sdk.rdf.reader.annotations.Rdf
    interface Untyped extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:label") String getLabel();
        @Predicate("uri:label") void setLabel(String label);
        @org.hypersona.sdk.rdf.reader.annotations.RdfProxy RdfProxy getReader();
    }

    @org.hypersona.sdk.rdf.reader.annotations.Rdf
    @Type("uri:TypedThing")
    interface TypedThing extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:label") String getLabel();
        @Predicate("uri:label") void setLabel(String label);
        @org.hypersona.sdk.rdf.reader.annotations.RdfProxy RdfProxy getReader();
    }

    @org.hypersona.sdk.rdf.reader.annotations.Rdf
    interface Parent extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:child") Child getChild();
        @Predicate("uri:child") void setChild(Child child);
        @org.hypersona.sdk.rdf.reader.annotations.RdfProxy RdfProxy getReader();
    }

    @org.hypersona.sdk.rdf.reader.annotations.Rdf
    interface Child {
        @Id String getId();
        @Predicate("uri:value") String getValue();
        @Predicate("uri:value") void setValue(String value);
    }

    @org.hypersona.sdk.rdf.reader.annotations.Rdf
    interface UntypedWithTags extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:tag") List<String> getTags();
        @Predicate("uri:tag") void setTags(List<String> tags);
        @org.hypersona.sdk.rdf.reader.annotations.RdfProxy RdfProxy getReader();
    }

    // A plain interface not annotated with @Rdf — used for validation tests.
    interface NotRdf {
        String getFoo();
    }

    // -------------------------------------------------------------------------

    @Nested
    class CreateWithBlankNode {

        @Test
        void createReturnsNonNullProxy() {
            var proxy = RdfProxy.create(Untyped.class);

            assertThat(proxy).isNotNull();
        }

        @Test
        void getIdReturnsNullForBlankNodeSubject() {
            var proxy = RdfProxy.create(Untyped.class);

            assertThat(proxy.getId()).isNull();
        }

        @Test
        void getIdResourceIsABNode() {
            var proxy = RdfProxy.create(Untyped.class);
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            assertThat(reader.getIdResource()).isInstanceOf(BNode.class);
        }

        @Test
        void modelContainsTypeTripleWhenInterfaceHasTypeAnnotation() {
            var proxy = RdfProxy.create(TypedThing.class);
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            var typeIri = VF.createIRI(RDF_TYPE);
            var expectedType = VF.createIRI("uri:TypedThing");

            assertThat(reader.getModel().contains(reader.getIdResource(), typeIri, expectedType))
                    .isTrue();
        }

        @Test
        void modelIsEmptyWhenInterfaceHasNoTypeAnnotation() {
            var proxy = RdfProxy.create(Untyped.class);
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            assertThatModel(reader.getModel()).isEmpty();
        }
    }

    // -------------------------------------------------------------------------

    @Nested
    class CreateWithIri {

        @Test
        void getIdReturnsIriString_createWithStringIri() {
            var proxy = RdfProxy.create(Untyped.class, "uri:my-subject");

            assertThat(proxy.getId()).isEqualTo("uri:my-subject");
        }

        @Test
        void getIdReturnsIriString_createWithResourceIri() {
            var subject = VF.createIRI("uri:my-subject");
            var proxy = RdfProxy.create(Untyped.class, subject);

            assertThat(proxy.getId()).isEqualTo("uri:my-subject");
        }

        @Test
        void getIdResourceIsAnIriNotABNode() {
            var proxy = RdfProxy.create(Untyped.class, "uri:iri-subject");
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            assertThat(reader.getIdResource()).isInstanceOf(IRI.class);
            assertThat(reader.getIdResource().isBNode()).isFalse();
        }

        @Test
        void modelContainsTypeTriple_createWithStringIri() {
            var proxy = RdfProxy.create(TypedThing.class, "uri:typed-1");
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            var typeIri = VF.createIRI(RDF_TYPE);
            var expectedType = VF.createIRI("uri:TypedThing");
            var subject = VF.createIRI("uri:typed-1");

            assertThat(reader.getModel().contains(subject, typeIri, expectedType)).isTrue();
        }

        @Test
        void createWithStringSubjectAndStringGraph_setsGraphContext() {
            var proxy = RdfProxy.create(Untyped.class, "uri:subject-str", "uri:graph-str");
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            assertThat(reader.getIdResource()).isEqualTo(VF.createIRI("uri:subject-str"));
            assertThat(reader).isInstanceOf(MutableRdfProxy.class);
            var mutable = (MutableRdfProxy) reader;
            assertThat(mutable.getGraphContext()).isPresent();
            assertThat(mutable.getGraphContext().get()).isEqualTo(VF.createIRI("uri:graph-str"));
        }

        @Test
        void createWithStringSubjectAndStringGraph_typeTripleInNamedGraph() {
            var proxy = RdfProxy.create(TypedThing.class, "uri:typed-str", "uri:graph-typed");
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            var graph = VF.createIRI("uri:graph-typed");
            var subject = VF.createIRI("uri:typed-str");
            var typeIri = VF.createIRI(RDF_TYPE);
            var expectedType = VF.createIRI("uri:TypedThing");

            assertThat(reader.getModel().contains(subject, typeIri, expectedType, graph)).isTrue();
        }
    }

    // -------------------------------------------------------------------------

    @Nested
    class CreateValidation {

        @Test
        void createWithNonRdfInterfaceThrowsIllegalArgumentException() {
            assertThatThrownBy(() -> RdfProxy.create(NotRdf.class))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void createWithNullClassThrows() {
            assertThatThrownBy(() -> RdfProxy.create(null))
                    .isInstanceOf(Exception.class);
        }
    }

    // -------------------------------------------------------------------------

    @Nested
    class SettersOnCreatedProxy {

        @Test
        void setStringLiteralAndReadBack() {
            var proxy = RdfProxy.create(Untyped.class, "uri:subject-1");
            proxy.setLabel("hello");

            assertThat(proxy.getLabel()).isEqualTo("hello");
        }

        @Test
        void setStringLiteralOnBlankNodeProxy() {
            var proxy = RdfProxy.create(Untyped.class);
            proxy.setLabel("blank-node-label");

            assertThat(proxy.getLabel()).isEqualTo("blank-node-label");
        }

        @Test
        void setPropertyTwiceReplacesFirstValue() {
            var proxy = RdfProxy.create(Untyped.class, "uri:overwrite-subject");
            proxy.setLabel("first");
            proxy.setLabel("second");

            assertThat(proxy.getLabel()).isEqualTo("second");

            // Verify only one triple for this predicate in the model
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();
            var matches = reader.getModel().filter(
                    VF.createIRI("uri:overwrite-subject"),
                    VF.createIRI("uri:label"),
                    null);
            assertThat(matches.size()).isEqualTo(1);
        }

        @Test
        void asOptionalOnCreatedTypedProxyReturnsPresent() {
            var proxy = RdfProxy.create(TypedThing.class, "uri:typed-check");
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            var optional = reader.asOptional(TypedThing.class);

            assertThat(optional).isPresent();
        }
    }

    // -------------------------------------------------------------------------

    @Nested
    class NestedObjectLinking {

        @Test
        void linkChildToParentWithIrisAndReadBack() {
            var parent = RdfProxy.create(Parent.class, "uri:parent-1");
            var child = RdfProxy.create(Child.class, "uri:child-1");
            child.setValue("child-value");

            parent.setChild(child);

            var retrievedChild = parent.getChild();
            assertThat(retrievedChild).isNotNull();
            assertThat(retrievedChild.getValue()).isEqualTo("child-value");
        }

        @Test
        void linkBlankNodeChildToBlankNodeParent() {
            var parent = RdfProxy.create(Parent.class);
            var child = RdfProxy.create(Child.class);
            child.setValue("bnode-child-value");

            parent.setChild(child);

            // The merged parent model should contain a linking triple
            var parentReader = RdfProxy.fromProxy(parent).orElseThrow();
            var childReader = RdfProxy.fromProxy(child).orElseThrow();

            assertThat(parentReader.getModel().contains(
                    parentReader.getIdResource(),
                    VF.createIRI("uri:child"),
                    childReader.getIdResource()
            )).isTrue();

            var retrievedChild = parent.getChild();
            assertThat(retrievedChild).isNotNull();
            assertThat(retrievedChild.getValue()).isEqualTo("bnode-child-value");
        }
    }

    // -------------------------------------------------------------------------

    @Nested
    class NamedGraphContext {

        private final IRI GRAPH = VF.createIRI("uri:my-graph");

        @Test
        void getGraphContextReturnsExpectedGraphIri() {
            var subject = VF.createIRI("uri:subject-graph");
            var proxy = RdfProxy.create(Untyped.class, subject, GRAPH);
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            assertThat(reader).isInstanceOf(MutableRdfProxy.class);
            var mutable = (MutableRdfProxy) reader;
            assertThat(mutable.getGraphContext()).isPresent();
            assertThat(mutable.getGraphContext().get()).isEqualTo(GRAPH);
        }

        @Test
        void typeTripleIsInNamedGraphOnCreation() {
            var subject = VF.createIRI("uri:typed-graph-subject");
            var proxy = RdfProxy.create(TypedThing.class, subject, GRAPH);
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            var typeIri = VF.createIRI(RDF_TYPE);
            var expectedType = VF.createIRI("uri:TypedThing");

            // The statement should be in the named graph context
            assertThat(reader.getModel().contains(subject, typeIri, expectedType, GRAPH)).isTrue();
        }

        @Test
        void setLiteralWritesToNamedGraph() {
            var subject = VF.createIRI("uri:literal-graph-subject");
            var proxy = RdfProxy.create(Untyped.class, subject, GRAPH);
            proxy.setLabel("graph-label");

            var reader = RdfProxy.fromProxy(proxy).orElseThrow();
            var predicate = VF.createIRI("uri:label");
            var literal = VF.createLiteral("graph-label");

            assertThat(reader.getModel().contains(subject, predicate, literal, GRAPH)).isTrue();
        }

        @Test
        void setResourceWritesToNamedGraph() {
            var parentSubject = VF.createIRI("uri:parent-graph");
            var childSubject = VF.createIRI("uri:child-graph");

            var parent = RdfProxy.create(Parent.class, parentSubject, GRAPH);
            var child = RdfProxy.create(Child.class, childSubject);

            parent.setChild(child);

            var reader = RdfProxy.fromProxy(parent).orElseThrow();
            var predicate = VF.createIRI("uri:child");

            assertThat(reader.getModel().contains(parentSubject, predicate, childSubject, GRAPH)).isTrue();
        }

        @Test
        void createWithoutGraphHasEmptyGraphContext() {
            var proxy = RdfProxy.create(Untyped.class, "uri:no-graph");
            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            assertThat(reader).isInstanceOf(MutableRdfProxy.class);
            var mutable = (MutableRdfProxy) reader;
            assertThat(mutable.getGraphContext()).isEmpty();
        }

        @Test
        void createWithoutGraphWritesToDefaultGraph() {
            var proxy = RdfProxy.create(Untyped.class, "uri:default-graph-subject");
            proxy.setLabel("default-label");

            var reader = RdfProxy.fromProxy(proxy).orElseThrow();
            assertThatModel(reader.getModel()).isDefaultGraph();
        }

        @Test
        void setLiteralsWritesListToNamedGraph() {
            var subject = VF.createIRI("uri:tags-graph-subject");
            var proxy = RdfProxy.create(UntypedWithTags.class, subject, GRAPH);
            proxy.setTags(List.of("alpha", "beta"));

            var reader = RdfProxy.fromProxy(proxy).orElseThrow();
            var predicate = VF.createIRI("uri:tag");

            var statementsInGraph = reader.getModel().filter(subject, predicate, null, GRAPH);
            assertThat(statementsInGraph).hasSize(2);

            var statementsOutsideGraph = reader.getModel().filter(subject, predicate, null)
                    .stream()
                    .filter(st -> !GRAPH.equals(st.getContext()))
                    .count();
            assertThat(statementsOutsideGraph).isZero();
        }

        @Test
        void nestedProxyMergeWritesIntoNamedGraph() {
            var parentSubject = VF.createIRI("uri:parent-merge-graph");
            var childSubject = VF.createIRI("uri:child-merge-graph");

            var parent = RdfProxy.create(Parent.class, parentSubject, GRAPH);
            var child = RdfProxy.create(Child.class, childSubject);
            child.setValue("nested-value");

            parent.setChild(child);

            var reader = RdfProxy.fromProxy(parent).orElseThrow();
            var predicate = VF.createIRI("uri:child");

            assertThat(reader.getModel().contains(parentSubject, predicate, childSubject, GRAPH)).isTrue();
        }
    }

    // -------------------------------------------------------------------------

    @Nested
    class ModelExtraction {

        @Test
        void fromProxyOnCreatedProxyReturnsPresent() {
            var proxy = RdfProxy.create(Untyped.class, "uri:extract-subject");

            var extracted = RdfProxy.fromProxy(proxy);

            assertThat(extracted).isPresent();
        }

        @Test
        void extractedReaderModelContainsExpectedTriplesAfterMutation() {
            var proxy = RdfProxy.create(Untyped.class, "uri:mutated-subject");
            proxy.setLabel("mutated-label");

            var reader = RdfProxy.fromProxy(proxy).orElseThrow();

            assertThatModel(reader.getModel())
                    .containsTriple("uri:mutated-subject", "uri:label", "mutated-label");
        }

        @Test
        void modelFromGraphContextProxyContainsQuadsInNamedGraph() {
            var graph = VF.createIRI("uri:extract-graph");
            var subject = VF.createIRI("uri:graph-model-subject");
            var proxy = RdfProxy.create(Untyped.class, subject, graph);
            proxy.setLabel("named-graph-label");

            var reader = RdfProxy.fromProxy(proxy).orElseThrow();
            var predicate = VF.createIRI("uri:label");
            var literal = VF.createLiteral("named-graph-label");

            // All triples are in the named graph
            assertThat(reader.getModel().contains(subject, predicate, literal, graph)).isTrue();
            // Not in default graph
            assertThat(reader.getModel()
                    .stream()
                    .filter(st -> st.getContext() == null)
                    .count()).isEqualTo(0);
        }
    }
}
