package org.hypersona.sdk.rdf.utils;

import com.apicatalog.rdf.Rdf;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class RdfUtilsTest {
	
	private final ValueFactory valueFactory = SimpleValueFactory.getInstance();

	@Nested
	class ToModel {

		@Test
		void convertsEmptyDataset() {
			var ds = Rdf.createDataset();

			var model = RdfUtils.toModel(ds);

			assertNotNull(model);
			assertTrue(model.isEmpty());
		}

		@Test
		void convertsQuads() {
			var ds = Rdf.createDataset();
			ds.add(Rdf.createNQuad(Rdf.createTriple(
					Rdf.createIRI("iri:subjectA"),
					Rdf.createIRI("iri:predicateA"),
					Rdf.createValue("objectA")),
					Rdf.createIRI("iri:graphA")));
			ds.add(Rdf.createNQuad(Rdf.createTriple(
							Rdf.createIRI("iri:subjectB"),
							Rdf.createIRI("iri:predicateB"),
							Rdf.createValue("objectB")),
					Rdf.createIRI("iri:graphB")));

			var model = RdfUtils.toModel(ds);

			assertNotNull(model);
			assertEquals(2, model.size());
		}

		@Test
		void convertsLangStrings() {
			var ds = Rdf.createDataset();
			ds.add(Rdf.createNQuad(Rdf.createTriple(
							Rdf.createIRI("iri:subjectA"),
							Rdf.createIRI("iri:predicateA"),
							Rdf.createLangString("testperson", "nl")),
					Rdf.createIRI("iri:graphA")));

			var model = RdfUtils.toModel(ds);

			assertNotNull(model);
			assertEquals(1, model.size());
			var statement = model.stream().findFirst().orElseThrow(() -> new RuntimeException("there is no statement"));
			assertEquals(valueFactory.createLiteral("testperson", "nl"), statement.getObject());
		}
	}

	@Nested
	class FromModel {
		
		@Test
		void convertsEmptyModel() {
			var model = new ModelBuilder().build();
			var ds = RdfUtils.fromModel(model);
			
			assertNotNull(ds);
			assertTrue(ds.getDefaultGraph().toList().isEmpty());
		}
		
		@Test
		void copiesStatements() {
			var model = new ModelBuilder()
					.add("http://test-id", "http://schema.org#name", "testperson")
					.build();
			
			var ds = RdfUtils.fromModel(model);
			
			assertNotNull(ds);
			assertEquals(1, ds.getDefaultGraph().toList().size());
		}
		
		@Test
		void copiesLangStrings() {
			var model = new ModelBuilder()
					.add("http://test-id", "http://schema.org#name", valueFactory.createLiteral("testperson", "nl"))
					.build();
			
			var ds = RdfUtils.fromModel(model);
			
			assertNotNull(ds);
			var statements = ds.getDefaultGraph().toList();
			assertEquals(1, statements.size());
			var lang = statements.get(0).getObject().asLiteral().getLanguage();
			assertTrue(lang.isPresent());
			assertEquals("nl", lang.get());
		}
	}

	@Nested
	class Cloning {

		@Test
		void clonesEmptyModel() {
			var model = new ModelBuilder()
					.build();
			var cloned = RdfUtils.clone(model);

			assertEquals(model, cloned);
		}

		@Test
		void clonesModelWithStatements() {
			var model = new ModelBuilder()
					.add("http://test-id-1", "http://schema.org#name", "testpersonA")
					.add("http://test-id-2", "http://schema.org#name", "testpersonB")
					.build();
			var cloned = RdfUtils.clone(model);

			assertEquals(model, cloned);
		}
	}

	@Nested
	class AddingStatements {

		@Test
		void addStringStatementToModel() {
			var model = new ModelBuilder()
					.build();

			RdfUtils.addStatement(model, "iri:subject", "iri:predicate", "object");

			var statement = model.stream().findFirst().orElseThrow(() -> new RuntimeException("there is no statement"));
			assertEquals("iri:subject", statement.getSubject().stringValue());
			assertEquals("iri:predicate", statement.getPredicate().stringValue());
			assertEquals("object", statement.getObject().stringValue());
		}

		@Test
		void addDateTimeStatementToModel() {
			var model = new ModelBuilder()
					.build();

			RdfUtils.addStatement(model, "iri:subject", "iri:predicate", OffsetDateTime.of(2023, 1, 1, 1, 1, 1, 1, ZoneOffset.UTC));

			var statement = model.stream().findFirst().orElseThrow(() -> new RuntimeException("there is no statement"));
			assertEquals("iri:subject", statement.getSubject().stringValue());
			assertEquals("iri:predicate", statement.getPredicate().stringValue());
			assertEquals("2023-01-01T01:01:01.000000001Z", statement.getObject().stringValue());
		}

		@Test
		void addUriStatementToModel() {
			var model = new ModelBuilder()
					.build();

			RdfUtils.addStatement(model, "iri:subject", "iri:predicate", URI.create("http://uri"));

			var statement = model.stream().findFirst().orElseThrow(() -> new RuntimeException("there is no statement"));
			assertEquals("iri:subject", statement.getSubject().stringValue());
			assertEquals("iri:predicate", statement.getPredicate().stringValue());
			assertEquals("http://uri", statement.getObject().stringValue());
		}
	}
}
