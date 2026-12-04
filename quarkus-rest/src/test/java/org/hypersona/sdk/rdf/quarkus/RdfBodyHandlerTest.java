package org.hypersona.sdk.rdf.quarkus;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.eclipse.rdf4j.rio.Rio;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class RdfBodyHandlerTest {

	private static final String SUBJECT = "urn:test:subject1";
	private static final String PRED_NAME = "urn:test:name";
	private static final String NAME_VALUE = "Alice";

	private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

	private final RdfBodyHandler handler = new RdfBodyHandler(
			new JsonLdToRdfConverter(null),
			new RdfToJsonLdConverter(null)
	);

	private Model createTestModel() {
		return new ModelBuilder()
				.subject(SUBJECT)
				.add(VF.createIRI(PRED_NAME), NAME_VALUE)
				.build();
	}

	private static Model parseRdf(byte[] data, RDFFormat format) {
		try {
			return Rio.parse(new ByteArrayInputStream(data), format);
		} catch (Exception e) {
			throw new RuntimeException("Failed to parse RDF output", e);
		}
	}

	private static JsonObject parseJson(String json) {
		return Json.createReader(new StringReader(json)).readObject();
	}

	private void assertContainsTestTriple(Model model) {
		assertThat(model)
				.isNotNull()
				.hasSize(1);
		assertThat(model.contains(
				VF.createIRI(SUBJECT),
				VF.createIRI(PRED_NAME),
				VF.createLiteral(NAME_VALUE)
		)).isTrue();
	}

	@Nested
	class ParseTurtle {

		@Test
		void parsesValidTurtle() {
			var turtle = "<urn:test:subject1> <urn:test:name> \"Alice\" .\n";
			var input = new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8));

			var model = handler.parseModel(input, RdfMediaTypes.TEXT_TURTLE_TYPE, false);

			assertContainsTestTriple(model);
		}

		@Test
		void parsesEmptyTurtle() {
			var input = new ByteArrayInputStream(new byte[0]);

			var model = handler.parseModel(input, RdfMediaTypes.TEXT_TURTLE_TYPE, false);

			assertThat(model)
					.isNotNull()
					.isEmpty();
		}

		@Test
		void throwsRdfBodyExceptionForMalformedTurtle() {
			var malformed = "this is not valid turtle {{{";
			var input = new ByteArrayInputStream(malformed.getBytes(StandardCharsets.UTF_8));

			assertThatThrownBy(() -> handler.parseModel(input, RdfMediaTypes.TEXT_TURTLE_TYPE, false))
					.isInstanceOf(RdfBodyException.class)
					.hasMessageContaining("Failed to parse RDF content as")
					.hasCauseInstanceOf(Exception.class);
		}
	}

	@Nested
	class WriteTurtle {

		@Test
		void writesValidTurtle() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.TEXT_TURTLE_TYPE, null, false);

			var parsed = parseRdf(output.toByteArray(), RDFFormat.TURTLE);
			assertContainsTestTriple(parsed);
		}
	}

	@Nested
	class ParseNQuads {

		@Test
		void parsesValidNQuads() {
			var nquads = "<urn:test:subject1> <urn:test:name> \"Alice\" .\n";
			var input = new ByteArrayInputStream(nquads.getBytes(StandardCharsets.UTF_8));

			var model = handler.parseModel(input, RdfMediaTypes.APPLICATION_N_QUADS_TYPE, false);

			assertContainsTestTriple(model);
		}
	}

	@Nested
	class WriteNQuads {

		@Test
		void writesValidNQuads() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.APPLICATION_N_QUADS_TYPE, null, false);

			var parsed = parseRdf(output.toByteArray(), RDFFormat.NQUADS);
			assertContainsTestTriple(parsed);
		}
	}

	@Nested
	class ParseRdfXml {

		@Test
		void parsesValidRdfXml() {
			var rdfXml = """
					<?xml version="1.0" encoding="UTF-8"?>
					<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
					  <rdf:Description rdf:about="urn:test:subject1">
					    <name xmlns="urn:test:">Alice</name>
					  </rdf:Description>
					</rdf:RDF>
					""";
			var input = new ByteArrayInputStream(rdfXml.getBytes(StandardCharsets.UTF_8));

			var model = handler.parseModel(input, RdfMediaTypes.APPLICATION_RDF_XML_TYPE, false);

			assertContainsTestTriple(model);
		}
	}

	@Nested
	class WriteRdfXml {

		@Test
		void writesValidRdfXml() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.APPLICATION_RDF_XML_TYPE, null, false);

			var parsed = parseRdf(output.toByteArray(), RDFFormat.RDFXML);
			assertContainsTestTriple(parsed);
		}
	}

	@Nested
	class ParseJsonLd {

		@Test
		void parsesValidJsonLd() {
			var jsonLd = """
					{
					  "@id": "urn:test:subject1",
					  "urn:test:name": "Alice"
					}
					""";
			var input = new ByteArrayInputStream(jsonLd.getBytes(StandardCharsets.UTF_8));

			var model = handler.parseModel(input, RdfMediaTypes.APPLICATION_LD_JSON_TYPE, true);

			assertContainsTestTriple(model);
		}

		@Test
		void throwsRdfBodyExceptionForMalformedJsonLd() {
			var malformed = "not valid json at all {{{";
			var input = new ByteArrayInputStream(malformed.getBytes(StandardCharsets.UTF_8));

			assertThatThrownBy(() -> handler.parseModel(input, RdfMediaTypes.APPLICATION_LD_JSON_TYPE, true))
					.isInstanceOf(RdfBodyException.class)
					.hasMessageContaining("Failed to parse JSON-LD content");
		}
	}

	@Nested
	class WriteJsonLd {

		private static final JsonObject EXPECTED_EXPANDED = parseJson("""
				{"@id":"urn:test:subject1","urn:test:name":"Alice"}
				""");

		@Test
		void writesValidJsonLd() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.APPLICATION_LD_JSON_TYPE, null, true);

			assertThat(parseJson(output.toString(StandardCharsets.UTF_8))).isEqualTo(EXPECTED_EXPANDED);
		}

		@Test
		void writesJsonLdWithEmptyContextUris() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					new String[0], true);

			assertThat(parseJson(output.toString(StandardCharsets.UTF_8))).isEqualTo(EXPECTED_EXPANDED);
		}

		@Test
		void writesJsonLdForApplicationJsonMediaType() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, MediaType.APPLICATION_JSON_TYPE, null, true);

			assertThat(parseJson(output.toString(StandardCharsets.UTF_8))).isEqualTo(EXPECTED_EXPANDED);
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class WriteModelErrorHandling {

		@Test
		void wrapsExceptionInRdfBodyExceptionWhenWriteFails() {
			var model = createTestModel();

			var subject = VF.createIRI(SUBJECT);

			// A null OutputStream causes Rio.write to throw, which gets wrapped
			assertThatThrownBy(() -> handler.writeModel(model, subject, null,
					RdfMediaTypes.TEXT_TURTLE_TYPE, null, false))
					.isInstanceOf(RdfBodyException.class)
					.hasMessageContaining("Failed to write RDF content as");
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class WriteJsonLdErrorHandling {

		@Mock
		RdfToJsonLdConverter failingConverter;

		@Test
		void wrapsExceptionInRdfBodyExceptionWhenConverterFails() {
			when(failingConverter.convert(any(RdfProxy.class), any()))
					.thenThrow(new RuntimeException("simulated conversion failure"));
			var failingHandler = new RdfBodyHandler(new JsonLdToRdfConverter(null), failingConverter);
			var model = createTestModel();
			var output = new ByteArrayOutputStream();
			var subject = VF.createIRI(SUBJECT);

			assertThatThrownBy(() -> failingHandler.writeModel(model, subject, output,
					RdfMediaTypes.APPLICATION_LD_JSON_TYPE, null, true))
					.isInstanceOf(RdfBodyException.class)
					.hasMessageContaining("Failed to write JSON-LD content")
					.hasCauseInstanceOf(RuntimeException.class);
		}
	}

	@Nested
	class ResolveRootSubject {

		@Test
		void resolvesSubjectByTypeAnnotation() {
			var model = new ModelBuilder()
					.subject("urn:test:other")
					.add(VF.createIRI("http://www.w3.org/1999/02/22-rdf-syntax-ns#type"), VF.createIRI("urn:type:Other"))
					.subject(SUBJECT)
					.add(VF.createIRI("http://www.w3.org/1999/02/22-rdf-syntax-ns#type"), VF.createIRI("urn:type:Person"))
					.add(VF.createIRI(PRED_NAME), NAME_VALUE)
					.build();

			var subject = RdfProxy.resolveRootSubject(model, TypedProxy.class);

			assertThat(subject).isEqualTo(VF.createIRI(SUBJECT));
		}

		@Test
		void fallsBackToFirstNonBlankSubject() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(PRED_NAME), NAME_VALUE)
					.build();

			var subject = RdfProxy.resolveRootSubject(model, UntypedProxy.class);

			assertThat(subject).isEqualTo(VF.createIRI(SUBJECT));
		}

		@Test
		void fallsBackToBlankNodeWhenNoIriSubjects() {
			var bnode = VF.createBNode("b0");
			var model = new ModelBuilder()
					.subject(bnode)
					.add(VF.createIRI(PRED_NAME), NAME_VALUE)
					.build();

			var subject = RdfProxy.resolveRootSubject(model, UntypedProxy.class);

			assertThat(subject).isEqualTo(bnode);
		}

		@Test
		void throwsForEmptyModel() {
			var model = new ModelBuilder().build();

			assertThatThrownBy(() -> RdfProxy.resolveRootSubject(model, UntypedProxy.class))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("No subject found in model");
		}

		@Test
		void throwsWhenTypedButNoMatchingSubject() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI("http://www.w3.org/1999/02/22-rdf-syntax-ns#type"), VF.createIRI("urn:type:Other"))
					.build();

			assertThatThrownBy(() -> RdfProxy.resolveRootSubject(model, TypedProxy.class))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("No subject found with rdf:type");
		}
	}

	@Rdf
	@Type("urn:type:Person")
	interface TypedProxy {
		@Id String getId();
	}

	@Rdf
	interface UntypedProxy {
		@Id String getId();
	}

	@Nested
	class UnsupportedMediaType {

		@Test
		void throwsForUnsupportedType() {
			var input = new ByteArrayInputStream(new byte[0]);

			assertThatThrownBy(() -> handler.parseModel(input, MediaType.APPLICATION_JSON_TYPE, false))
					.isInstanceOf(IllegalArgumentException.class);
		}
	}
}
