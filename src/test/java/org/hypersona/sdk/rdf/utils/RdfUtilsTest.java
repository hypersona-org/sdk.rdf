package org.hypersona.sdk.rdf.utils;

import com.apicatalog.rdf.lang.XsdConstants;
import com.apicatalog.rdf.primitive.LangString;
import com.apicatalog.rdf.primitive.Literal;
import com.apicatalog.rdf.primitive.Quad;
import com.apicatalog.rdf.primitive.Resource;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;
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
			var ds = new OrderedQuadDataset();

			var model = RdfUtils.toModel(ds);

			assertNotNull(model);
			assertTrue(model.isEmpty());
		}

		@Test
		void convertsQuads() {
			var ds = new OrderedQuadDataset();
			ds.add(Quad.of(
					Resource.createIRI("iri:subjectA"),
					Resource.createIRI("iri:predicateA"),
					Literal.of("objectA", XsdConstants.STRING),
					Resource.createIRI("iri:graphA")));
			ds.add(Quad.of(
							Resource.createIRI("iri:subjectB"),
							Resource.createIRI("iri:predicateB"),
					Literal.of("objectB", XsdConstants.STRING),
					Resource.createIRI("iri:graphB")));

			var model = RdfUtils.toModel(ds);

			assertNotNull(model);
			assertEquals(2, model.size());
		}

		@Test
		void convertsLangStrings() {
			var ds = new OrderedQuadDataset();
			ds.add(Quad.of(
							Resource.createIRI("iri:subjectA"),
							Resource.createIRI("iri:predicateA"),
					LangString.of("testperson", null, "nl"),
					Resource.createIRI("iri:graphA")));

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
			assertTrue(ds.defaultGraph().stream().toList().isEmpty());
		}

		@Test
		void copiesStatements() {
			var model = new ModelBuilder()
					.add("http://test-id", "http://schema.org#name", "testperson")
					.build();

			var ds = RdfUtils.fromModel(model);

			assertNotNull(ds);
			assertEquals(1, ds.defaultGraph().stream().toList().size());
		}

		@Test
		void copiesLangStrings() {
			var model = new ModelBuilder()
					.add("http://test-id", "http://schema.org#name", valueFactory.createLiteral("testperson", "nl"))
					.build();

			var ds = RdfUtils.fromModel(model);

			assertNotNull(ds);
			var statements = ds.defaultGraph().stream().toList();
			assertEquals(1, statements.size());
			var lang = statements.getFirst().object().asLiteral().language();
			assertTrue(lang.isPresent());
			assertEquals("nl", lang.get());
		}

		@Test
		void copiesResourceObjects() {
			var objectIri = valueFactory.createIRI("http://schema.org#Person");
			var model = new ModelBuilder()
					.add("http://test-id", "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", objectIri)
					.build();

			var ds = RdfUtils.fromModel(model);

			assertNotNull(ds);
			var statements = ds.defaultGraph().stream().toList();
			assertEquals(1, statements.size());
			var object = statements.getFirst().object();
			assertTrue(object.isResource());
			assertTrue(object.asResource().isIRI());
			assertEquals("http://schema.org#Person", object.asResource().value());
		}

		@Test
		void copiesBNodeObjects() {
			var bNode = valueFactory.createBNode("b1");
			var model = new ModelBuilder().build();
			model.add(valueFactory.createIRI("http://test-id"),
					valueFactory.createIRI("http://schema.org#relatedTo"),
					bNode);

			var ds = RdfUtils.fromModel(model);

			assertNotNull(ds);
			var statements = ds.defaultGraph().stream().toList();
			assertEquals(1, statements.size());
			var object = statements.getFirst().object();
			assertTrue(object.isResource());
			assertTrue(object.asResource().isBlank());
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
