package org.hypersona.sdk.rdf.utils;

import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class RdfUtilsTest {
	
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
