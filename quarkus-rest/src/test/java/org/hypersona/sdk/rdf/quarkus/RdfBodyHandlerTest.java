package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MediaType;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.reader.RdfReader;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Type;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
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

	private void assertContainsTestTriple(Model model) {
		assertThat(model).isNotNull();
		assertThat(model).hasSize(1);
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

			var model = handler.parseModel(input, RdfMediaTypes.TEXT_TURTLE_TYPE);

			assertContainsTestTriple(model);
		}

		@Test
		void parsesEmptyTurtle() {
			var input = new ByteArrayInputStream(new byte[0]);

			var model = handler.parseModel(input, RdfMediaTypes.TEXT_TURTLE_TYPE);

			assertThat(model).isNotNull();
			assertThat(model).isEmpty();
		}

		@Test
		void throwsRdfBodyExceptionForMalformedTurtle() {
			var malformed = "this is not valid turtle {{{";
			var input = new ByteArrayInputStream(malformed.getBytes(StandardCharsets.UTF_8));

			assertThatThrownBy(() -> handler.parseModel(input, RdfMediaTypes.TEXT_TURTLE_TYPE))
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

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.TEXT_TURTLE_TYPE, null);

			var turtle = output.toString(StandardCharsets.UTF_8);
			assertThat(turtle).contains("<urn:test:subject1>");
			assertThat(turtle).contains("<urn:test:name>");
			assertThat(turtle).contains("\"Alice\"");
		}
	}

	@Nested
	class ParseNQuads {

		@Test
		void parsesValidNQuads() {
			var nquads = "<urn:test:subject1> <urn:test:name> \"Alice\" .\n";
			var input = new ByteArrayInputStream(nquads.getBytes(StandardCharsets.UTF_8));

			var model = handler.parseModel(input, RdfMediaTypes.APPLICATION_N_QUADS_TYPE);

			assertContainsTestTriple(model);
		}
	}

	@Nested
	class WriteNQuads {

		@Test
		void writesValidNQuads() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.APPLICATION_N_QUADS_TYPE, null);

			var nquads = output.toString(StandardCharsets.UTF_8);
			assertThat(nquads).contains("<urn:test:subject1>");
			assertThat(nquads).contains("<urn:test:name>");
			assertThat(nquads).contains("\"Alice\"");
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

			var model = handler.parseModel(input, RdfMediaTypes.APPLICATION_RDF_XML_TYPE);

			assertContainsTestTriple(model);
		}
	}

	@Nested
	class WriteRdfXml {

		@Test
		void writesValidRdfXml() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.APPLICATION_RDF_XML_TYPE, null);

			var rdfXml = output.toString(StandardCharsets.UTF_8);
			assertThat(rdfXml).contains("urn:test:subject1");
			assertThat(rdfXml).contains("Alice");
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

			var model = handler.parseModel(input, RdfMediaTypes.APPLICATION_LD_JSON_TYPE);

			assertContainsTestTriple(model);
		}

		@Test
		void throwsRdfBodyExceptionForMalformedJsonLd() {
			var malformed = "not valid json at all {{{";
			var input = new ByteArrayInputStream(malformed.getBytes(StandardCharsets.UTF_8));

			assertThatThrownBy(() -> handler.parseModel(input, RdfMediaTypes.APPLICATION_LD_JSON_TYPE))
					.isInstanceOf(RdfBodyException.class)
					.hasMessageContaining("Failed to parse JSON-LD content");
		}
	}

	@Nested
	class WriteJsonLd {

		@Test
		void writesValidJsonLd() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.APPLICATION_LD_JSON_TYPE, null);

			var jsonLd = output.toString(StandardCharsets.UTF_8);
			assertThat(jsonLd).contains("urn:test:subject1");
			assertThat(jsonLd).contains("urn:test:name");
			assertThat(jsonLd).contains("Alice");
		}

		@Test
		void writesJsonLdWithEmptyContextUris() {
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			handler.writeModel(model, VF.createIRI(SUBJECT), output, RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					new String[0]);

			var jsonLd = output.toString(StandardCharsets.UTF_8);
			assertThat(jsonLd).contains("urn:test:subject1");
		}
	}

	@Nested
	@ExtendWith(MockitoExtension.class)
	class WriteModelErrorHandling {

		@Test
		void wrapsExceptionInRdfBodyExceptionWhenWriteFails() {
			var model = createTestModel();

			// A null OutputStream causes Rio.write to throw, which gets wrapped
			assertThatThrownBy(() -> handler.writeModel(model, VF.createIRI(SUBJECT), null,
					RdfMediaTypes.TEXT_TURTLE_TYPE, null))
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
			when(failingConverter.convert(any(RdfReader.class), any()))
					.thenThrow(new RuntimeException("simulated conversion failure"));
			var failingHandler = new RdfBodyHandler(new JsonLdToRdfConverter(null), failingConverter);
			var model = createTestModel();
			var output = new ByteArrayOutputStream();

			assertThatThrownBy(() -> failingHandler.writeModel(model, VF.createIRI(SUBJECT), output,
					RdfMediaTypes.APPLICATION_LD_JSON_TYPE, null))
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

			var subject = RdfReader.resolveRootSubject(model, TypedProxy.class);

			assertThat(subject).isEqualTo(VF.createIRI(SUBJECT));
		}

		@Test
		void fallsBackToFirstNonBlankSubject() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(PRED_NAME), NAME_VALUE)
					.build();

			var subject = RdfReader.resolveRootSubject(model, UntypedProxy.class);

			assertThat(subject).isEqualTo(VF.createIRI(SUBJECT));
		}

		@Test
		void fallsBackToBlankNodeWhenNoIriSubjects() {
			var bnode = VF.createBNode("b0");
			var model = new ModelBuilder()
					.subject(bnode)
					.add(VF.createIRI(PRED_NAME), NAME_VALUE)
					.build();

			var subject = RdfReader.resolveRootSubject(model, UntypedProxy.class);

			assertThat(subject).isEqualTo(bnode);
		}

		@Test
		void throwsForEmptyModel() {
			var model = new ModelBuilder().build();

			assertThatThrownBy(() -> RdfReader.resolveRootSubject(model, UntypedProxy.class))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("No subject found in model");
		}

		@Test
		void throwsWhenTypedButNoMatchingSubject() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI("http://www.w3.org/1999/02/22-rdf-syntax-ns#type"), VF.createIRI("urn:type:Other"))
					.build();

			assertThatThrownBy(() -> RdfReader.resolveRootSubject(model, TypedProxy.class))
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

			assertThatThrownBy(() -> handler.parseModel(input, MediaType.APPLICATION_JSON_TYPE))
					.isInstanceOf(IllegalArgumentException.class);
		}
	}
}
