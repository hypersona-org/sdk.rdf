package org.hypersona.sdk.rdf.reader;

import static org.hypersona.sdk.rdf.ModelAssert.assertThatModel;
import static org.hypersona.sdk.rdf.ModelTestHelpers.emptyModel;
import static org.hypersona.sdk.rdf.ModelTestHelpers.modelBuilderWithId;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.eclipse.rdf4j.model.ValueFactory;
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
		var reader = new SubModelBuilder(model, rootId)
				.predicate(pred)
				.build();
				
		var sub = reader.getModel();
        var stat = sub.iterator().next();
		
        assertAll(
    		() -> assertNotNull(sub),
    		() -> assertEquals(reader.getIdResource(), subId),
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
		var reader = new SubModelBuilder(model, rootId)
				.subject(subId)
				.build();
        
        var sub = reader.getModel();
        var stat = sub.iterator().next();
        
        assertAll(
            () -> assertNotNull(sub),
            () -> assertEquals(reader.getIdResource(), subId),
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
		
		var reader = new SubModelBuilder(model, rootId)
				.predicate(pred)
				.build();
		        
        var sub = reader.getModel();
        var stat = sub.iterator().next();
        
        assertAll(
            () -> assertNotNull(sub),
            () -> assertEquals(reader.getIdResource(), subId),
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
		var reader = new SubModelBuilder(model, rootId)
				.predicate(pred)
				.build();
                
        var sub = reader.getModel();
        var stat = sub.iterator().next();
        
        assertAll(
            () -> assertNotNull(sub),
            () -> assertEquals(reader.getIdResource(), subId),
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
			
			var reader = new SubModelBuilder(model, rootId)
					.predicate(pred)
					.build();

	        var sub = reader.getModel();
            var grandchild = sub.filter(subSubId, null, null);
            var stat = grandchild.iterator().next();
	        
	        assertAll(
	                () -> assertNotNull(sub),
	                () -> assertEquals(reader.getIdResource(), subId),
	                () -> assertEquals(3, sub.size()),
	                () -> assertEquals(1, grandchild.size()),
	                () -> assertEquals("grandchild node", stat.getObject().stringValue()));
		}
		
		@Test
		void overMultipleGraphs() {
			var rootId = valueFactory.createIRI("http://root");
			var subId = valueFactory.createIRI("http://sub");
			var subSubId = valueFactory.createBNode();
			var subGraph = valueFactory.createBNode();
			var pred = valueFactory.createIRI("http://pred");
			var model = modelBuilderWithId(rootId)
					.add(pred, subId)
					.subject(subId)
					.add("http://schema.org/name", "child node")
					.add(pred, subGraph)
					.namedGraph(subGraph)
					.subject(subSubId)
					.add("http://schema.org/name", "grandchild node")
					.build();
			
			var reader = new SubModelBuilder(model, rootId)
					.predicate(pred)
					.build();

            var sub = reader.getModel();
            var grandchild = sub.filter(subSubId, null, null, subGraph);
            var stat = grandchild.iterator().next();
            
            assertAll(
                    () -> assertNotNull(sub),
                    () -> assertEquals(reader.getIdResource(), subId),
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
			
			var reader = new SubModelBuilder(model, rootId)
					.predicate(pred)
                    .build();

            var sub = reader.getModel();
            var grandchild = sub.filter(subSubId, null, null);
            var stat = grandchild.iterator().next();
            
            assertAll(
                    () -> assertNotNull(sub),
                    () -> assertEquals(reader.getIdResource(), subId),
                    () -> assertEquals(4, sub.size()),
                    () -> assertEquals(2, grandchild.size()),
                    () -> assertEquals("grandchild node", stat.getObject().stringValue()));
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

        var reader = new SubModelBuilder(model, valueFactory.createIRI("https://example.com/credentials/23894672394"))
                .predicate(valueFactory.createIRI("https://w3id.org/security#proof"))
                .build();
        
        var proof = reader.getModel();
      
        assertEquals(4, proof.size());
	}
	
}
