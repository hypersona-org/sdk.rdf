package org.hypersona.sdk.rdf.proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hypersona.sdk.rdf.ModelAssert.assertThatModel;
import static org.hypersona.sdk.rdf.ModelTestHelpers.emptyModel;
import static org.hypersona.sdk.rdf.ModelTestHelpers.modelBuilderWithId;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.stream.IntStream;

import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SubModelBuilderTest {

	private final ValueFactory valueFactory = SimpleValueFactory.getInstance();
	
	@Test
	void whenNoPredicateAndSubject_fails() {
		var model = emptyModel();
		var builder = new SubModelBuilder(model, valueFactory.createIRI("http://test"));
		assertThrows(IllegalStateException.class, builder::build);
	}
	
	@Test
	void empty_forEmptyModel() {
		var model = emptyModel();
		var sub = new SubModelBuilder(model, valueFactory.createIRI("http://test"))
				.predicate(valueFactory.createIRI("http://test-pred"))
				.build()
				.getModel();
		
		assertThatModel(sub).isEmpty();
	}
	
	@Test
	void subModelInSameGraphForPredicate() {
		var rootId = valueFactory.createIRI("http://root");
		var subId = valueFactory.createBNode();
		var pred = valueFactory.createIRI("http://pred");
		var model = modelBuilderWithId(rootId)
				.add(pred, subId)
				.subject(subId)
				.add("http://schema.org/name", "test node")
				.build();
		var rdfProxy = new SubModelBuilder(model, rootId)
				.predicate(pred)
				.build();
				
		var sub = rdfProxy.getModel();
        var stat = sub.iterator().next();
		
        assertAll(
    		() -> assertNotNull(sub),
    		() -> assertEquals(rdfProxy.getIdResource(), subId),
    		() -> assertEquals(1, sub.size()),
    		() -> assertEquals(subId, stat.getSubject()),
    		() -> assertEquals("test node", stat.getObject().stringValue()));
	}
	
	@Test
	void subModelInSameGraphForSubject() {
		var rootId = valueFactory.createIRI("http://root");
		var subId = valueFactory.createBNode();
		var model = modelBuilderWithId(rootId)
				.add("http://pred", subId)
				.subject(subId)
				.add("http://schema.org/name", "test node")
				.build();
		var rdfProxy = new SubModelBuilder(model, rootId)
				.subject(subId)
				.build();
        
        var sub = rdfProxy.getModel();
        var stat = sub.iterator().next();
        
        assertAll(
            () -> assertNotNull(sub),
            () -> assertEquals(rdfProxy.getIdResource(), subId),
            () -> assertEquals(1, sub.size()),
            () -> assertEquals(subId, stat.getSubject()),
            () -> assertEquals("test node", stat.getObject().stringValue()));
	}
	
	@Test
	void inDifferentGraph() {
		var rootId = valueFactory.createIRI("http://root");
		var subId = valueFactory.createBNode();
		var pred = valueFactory.createIRI("http://pred");
		var graph = valueFactory.createBNode();
		var model = modelBuilderWithId(rootId)
				.add(pred, graph)
				.namedGraph(graph)
				.subject(subId)
				.add("http://schema.org/name", "test node")
				.build();
		
		var rdfProxy = new SubModelBuilder(model, rootId)
				.predicate(pred)
				.graphRef(true)
				.build();

        var sub = rdfProxy.getModel();
        var stat = sub.iterator().next();

        assertAll(
            () -> assertNotNull(sub),
            () -> assertEquals(rdfProxy.getIdResource(), subId),
            () -> assertEquals(1, sub.size()),
            () -> assertEquals(subId, stat.getSubject()),
            () -> assertEquals("test node", stat.getObject().stringValue()));
	}

	@Test
	void whenStatementOrderIsReversed() {
		var rootId = valueFactory.createIRI("http://root");
		var subId = valueFactory.createBNode();
		var pred = valueFactory.createIRI("http://pred");
		var model = modelBuilderWithId(rootId)
				.subject(subId)
				.add("http://schema.org/name", "test node")
				.add(rootId, pred, subId)
				.build();
		var rdfProxy = new SubModelBuilder(model, rootId)
				.predicate(pred)
				.build();
                
        var sub = rdfProxy.getModel();
        var stat = sub.iterator().next();
        
        assertAll(
            () -> assertNotNull(sub),
            () -> assertEquals(rdfProxy.getIdResource(), subId),
            () -> assertEquals(1, sub.size()),
            () -> assertEquals(subId, stat.getSubject()),
            () -> assertEquals("test node", stat.getObject().stringValue()));
	}
	
	@Nested
	class RecursiveSubModels {
		
		@Test
		void inSameGraph() {
			var rootId = valueFactory.createIRI("http://root");
			var subId = valueFactory.createIRI("http://sub");
			var subSubId = valueFactory.createBNode();
			var pred = valueFactory.createIRI("http://pred");
			var model = modelBuilderWithId(rootId)
					.add(pred, subId)
					.subject(subId)
					.add("http://schema.org/name", "child node")
					.add(pred, subSubId)
					.subject(subSubId)
					.add("http://schema.org/name", "grandchild node")
					.build();
			
			var rdfProxy = new SubModelBuilder(model, rootId)
					.predicate(pred)
					.build();

	        var sub = rdfProxy.getModel();
            var grandchild = sub.filter(subSubId, null, null);
            var stat = grandchild.iterator().next();
	        
	        assertAll(
	                () -> assertNotNull(sub),
	                () -> assertEquals(rdfProxy.getIdResource(), subId),
	                () -> assertEquals(3, sub.size()),
	                () -> assertEquals(1, grandchild.size()),
	                () -> assertEquals("grandchild node", stat.getObject().stringValue()));
		}
		
		@Test
		void ignoresParentReferences() {
			var rootId = valueFactory.createIRI("http://root");
			var subId = valueFactory.createIRI("http://sub");
			var subSubId = valueFactory.createBNode();
			var pred = valueFactory.createIRI("http://pred");
			var model = modelBuilderWithId(rootId)
					.add(pred, subId)
					.subject(subId)
					.add("http://schema.org/name", "child node")
					.add(pred, subSubId)
					.subject(subSubId)
					.add("http://schema.org/name", "grandchild node")
					// Refer back to the parent
					.add("http://schema.org/parent", rootId)
					.build();
			
			var rdfProxy = new SubModelBuilder(model, rootId)
					.predicate(pred)
                    .build();

            var sub = rdfProxy.getModel();
            var grandchild = sub.filter(subSubId, null, null);
            var stat = grandchild.iterator().next();
            
            assertAll(
                    () -> assertNotNull(sub),
                    () -> assertEquals(rdfProxy.getIdResource(), subId),
                    () -> assertEquals(4, sub.size()),
                    () -> assertEquals(2, grandchild.size()),
                    () -> assertEquals("grandchild node", stat.getObject().stringValue()));
		}
	}
	
	@Nested
	class MultipleMatches {

		@Test
		void throwsWhenMultipleStatementsMatchPredicate() {
			var rootId = valueFactory.createIRI("http://root");
			var sub1 = valueFactory.createBNode();
			var sub2 = valueFactory.createBNode();
			var pred = valueFactory.createIRI("http://pred");
			var model = modelBuilderWithId(rootId)
					.add(pred, sub1)
					.add(pred, sub2)
					.subject(sub1)
					.add("http://schema.org/name", "first")
					.subject(sub2)
					.add("http://schema.org/name", "second")
					.build();

			var builder = new SubModelBuilder(model, rootId).predicate(pred);

			assertThatThrownBy(builder::build)
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("Expected single match");
		}
	}

	@Nested
	class GraphRootSubjectResolution {

		@Test
		void prefersIriOverBlankNodeAsRoot() {
			var rootId = valueFactory.createIRI("http://root");
			var graph = valueFactory.createBNode();
			var iriSubject = valueFactory.createIRI("http://iri-subject");
			var blankSubject = valueFactory.createBNode();
			var pred = valueFactory.createIRI("http://pred");
			var model = modelBuilderWithId(rootId)
					.add(pred, graph)
					.namedGraph(graph)
					.subject(blankSubject)
					.add("http://schema.org/name", "blank node")
					.subject(iriSubject)
					.add("http://schema.org/name", "iri node")
					.build();

			var rdfProxy = new SubModelBuilder(model, rootId)
					.predicate(pred)
					.build();

			assertThat(rdfProxy.getIdResource()).isEqualTo(iriSubject);
		}

		@Test
		void fallsBackToBlankNodeWhenNoIriRoots() {
			var rootId = valueFactory.createIRI("http://root");
			var graph = valueFactory.createBNode();
			var blankSubject = valueFactory.createBNode();
			var pred = valueFactory.createIRI("http://pred");
			var model = modelBuilderWithId(rootId)
					.add(pred, graph)
					.namedGraph(graph)
					.subject(blankSubject)
					.add("http://schema.org/name", "blank node only")
					.build();

			var rdfProxy = new SubModelBuilder(model, rootId)
					.predicate(pred)
					.build();

			assertThat(rdfProxy.getIdResource()).isEqualTo(blankSubject);
		}

		@Test
		void resolvesRootWhenAllSubjectsAreAlsoObjects() {
			// All subjects appear as objects of other statements - triggers fallback path
			var rootId = valueFactory.createIRI("http://root");
			var graph = valueFactory.createBNode();
			var sub1 = valueFactory.createIRI("http://sub1");
			var sub2 = valueFactory.createIRI("http://sub2");
			var pred = valueFactory.createIRI("http://pred");
			var link = valueFactory.createIRI("http://link");
			var model = modelBuilderWithId(rootId)
					.add(pred, graph)
					.namedGraph(graph)
					.subject(sub1)
					.add(link, sub2)
					.subject(sub2)
					.add(link, sub1)
					.build();

			var rdfProxy = new SubModelBuilder(model, rootId)
					.predicate(pred)
					.build();

			// Both are roots since both are also objects - should still pick an IRI
			assertThat(rdfProxy.getIdResource()).isNotNull();
			assertThat(rdfProxy.getIdResource().isIRI()).isTrue();
		}
	}

	@Nested
	class StatementBasedBuild {

		@Test
		void throwsWhenStatementObjectIsLiteral() {
			var rootId = valueFactory.createIRI("http://root");
			var pred = valueFactory.createIRI("http://pred");
			var model = modelBuilderWithId(rootId)
					.add(pred, "literal value")
					.build();
			var literalStatement = model.filter(rootId, pred, null).iterator().next();

			var builder = new SubModelBuilder(model, rootId).statement(literalStatement);

			assertThatThrownBy(builder::build)
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("object is not a resource");
		}
	}

	@Test
	void fromVerifiableCredential() {
	    var type = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
	    
        var rootId = valueFactory.createIRI("https://example.com/credentials/23894672394");
        var proofId = valueFactory.createBNode();
        var proofGraph = valueFactory.createBNode();
        var credentialSubjectId = valueFactory.createBNode();

        var model = modelBuilderWithId(rootId)
                    .add(type, "https://www.w3.org/2018/credentials#VerifiableCredential")
                    .add(type, "https://w3id.org/vc-revocation-list-2020#RevocationList2020Credential")
                    .add("https://w3id.org/security#proof", proofGraph)
                    .add("https://www.w3.org/2018/credentials#credentialSubject ", credentialSubjectId)
                .subject(credentialSubjectId)
                    .add(type, "https://w3id.org/vc-revocation-list-2020#RevocationList2020")
                    .add("https://w3id.org/vc-revocation-list-2020#encodedList", 12342)
                .namedGraph(proofGraph)
                .subject(proofId)
                    .add(type, "https://w3id.org/security#Ed25519Signature2020")
                    .add("https://w3id.org/security#proofPurpose", "https://w3id.org/security#assertionMethod")
                    .add("https://w3id.org/security#proofValue", "abcd")
                    .add("https://w3id.org/security#verificationMethod", "https://method-key")
                .build();

        var rdfProxy = new SubModelBuilder(model, valueFactory.createIRI("https://example.com/credentials/23894672394"))
                .predicate(valueFactory.createIRI("https://w3id.org/security#proof"))
                .graphRef(true)
                .build();
        
        var proof = rdfProxy.getModel();
      
        assertEquals(4, proof.size());
	}

	@Test
	void densePartVisitsEachResourceOnce() {
		var pred = valueFactory.createIRI("http://pred");
		var model = new LinkedHashModel();
		var nodes = IntStream.range(0, 40).mapToObj(i -> valueFactory.createIRI("http://node/" + i)).toList();
		nodes.forEach(from -> nodes.forEach(to -> model.add(from, pred, to)));

		var sub = assertTimeoutPreemptively(Duration.ofSeconds(5),
				() -> new SubModelBuilder(model, nodes.getFirst()).subject(nodes.get(1)).build().getModel());

		assertThat(sub).hasSize(39 * 40);
		assertThat(sub.subjects()).doesNotContain(nodes.getFirst());
	}

	@Test
	void longChainIsRead() {
		var pred = valueFactory.createIRI("http://pred");
		var model = new LinkedHashModel();
		var length = 20_000;
		for (var i = 0; i < length; i++) {
			model.add(valueFactory.createIRI("http://node/" + i), pred, valueFactory.createIRI("http://node/" + (i + 1)));
		}

		var sub = new SubModelBuilder(model, null).subject(valueFactory.createIRI("http://node/0")).build().getModel();

		assertThat(sub).hasSize(length);
	}
}
