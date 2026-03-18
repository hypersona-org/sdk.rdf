package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MultivaluedHashMap;
import org.hypersona.sdk.rdf.jsonld.JsonLdConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.reader.RdfReader;
import org.hypersona.sdk.rdf.reader.RdfReaderAware;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Reader;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hypersona.sdk.rdf.quarkus.ModelAssert.assertThatModel;

class RdfMessageBodyWriterTest {

	private static final String SUBJECT = "urn:test:person1";
	private static final String PRED_NAME = "urn:test:name";

	private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

	@Rdf
	interface TestPerson extends RdfReaderAware {
		@Id String getId();
		@Predicate(PRED_NAME) String getName();
		@Reader RdfReader getReader();
	}

	@Rdf
	interface NonReaderAwareProxy {
		@Id String getId();
	}

	interface NotRdfType {
		String getValue();
	}

	private final RdfBodyHandler bodyHandler = new RdfBodyHandler(
			new JsonLdConverter(null),
			new RdfToJsonLdConverter(null)
	);

	private final RdfMessageBodyWriter writer = new RdfMessageBodyWriter(bodyHandler, null);

	// Writer with a CDI context resolver that returns an empty context (no external resolution needed)
	private final JsonLdContextResolver testResolver = rdfType -> new String[]{};
	private final RdfMessageBodyWriter writerWithResolver = new RdfMessageBodyWriter(bodyHandler, testResolver);

	private TestPerson createTestProxy() {
		var model = new ModelBuilder()
				.subject(SUBJECT)
				.add(VF.createIRI(PRED_NAME), "Alice")
				.build();

		assertThatModel(model)
				.hasSubject(SUBJECT)
				.hasPredicate(PRED_NAME)
				.hasObjectLiteral("Alice")
				.isDefaultGraph();

		var reader = new RdfReader(model, VF.createIRI(SUBJECT));
		return reader.as(TestPerson.class);
	}

	@Nested
	class IsWriteable {

		@Test
		void returnsTrueForRdfProxy() {
			var proxy = createTestProxy();
			assertThat(writer.isWriteable(proxy.getClass(), TestPerson.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE)).isTrue();
		}

		@Test
		void returnsFalseForNonRdfType() {
			assertThat(writer.isWriteable(String.class, String.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE)).isFalse();
		}

		@Test
		void returnsFalseForPlainInterface() {
			assertThat(writer.isWriteable(NotRdfType.class, NotRdfType.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE)).isFalse();
		}
	}

	@Nested
	class WriteTo {

		@Test
		void writesProxyAsTurtle() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
					new MultivaluedHashMap<>(), output);

			var turtle = output.toString(StandardCharsets.UTF_8);
			assertThat(turtle).contains("<urn:test:person1>");
			assertThat(turtle).contains("<urn:test:name>");
			assertThat(turtle).contains("\"Alice\"");
		}

		@Test
		void writesProxyAsNQuads() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_N_QUADS_TYPE,
					new MultivaluedHashMap<>(), output);

			var nquads = output.toString(StandardCharsets.UTF_8);
			assertThat(nquads).contains("<urn:test:person1>");
			assertThat(nquads).contains("\"Alice\"");
		}

		@Test
		void writesProxyAsRdfXml() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_RDF_XML_TYPE,
					new MultivaluedHashMap<>(), output);

			var rdfXml = output.toString(StandardCharsets.UTF_8);
			assertThat(rdfXml).contains("urn:test:person1");
			assertThat(rdfXml).contains("Alice");
		}

		@Test
		void writesProxyAsJsonLd() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					new MultivaluedHashMap<>(), output);

			var jsonLd = output.toString(StandardCharsets.UTF_8);
			assertThat(jsonLd).contains("urn:test:person1");
			assertThat(jsonLd).contains("Alice");
		}
	}

	@Nested
	class ContextResolution {

		@Test
		void resolverOverridesAnnotation() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writerWithResolver.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					new MultivaluedHashMap<>(), output);

			var jsonLd = output.toString(StandardCharsets.UTF_8);
			assertThat(jsonLd).contains("urn:test:person1");
			assertThat(jsonLd).contains("Alice");
		}

		@Test
		void resolverReturningNullFallsBackToAnnotation() throws Exception {
			JsonLdContextResolver nullResolver = rdfType -> null;
			var writerWithNullResolver = new RdfMessageBodyWriter(bodyHandler, nullResolver);

			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writerWithNullResolver.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					new MultivaluedHashMap<>(), output);

			var jsonLd = output.toString(StandardCharsets.UTF_8);
			assertThat(jsonLd).contains("urn:test:person1");
		}

		@Rdf
		@JsonLdContext({"https://schema.org/context", "https://example.org/v1"})
		interface AnnotatedPerson extends RdfReaderAware {
			@Id String getId();
			@Predicate(PRED_NAME) String getName();
			@Reader RdfReader getReader();
		}

		@Test
		void annotationProvidesMultipleContexts() {
			var annotation = AnnotatedPerson.class.getAnnotation(JsonLdContext.class);
			assertThat(annotation.value()).containsExactly(
					"https://schema.org/context",
					"https://example.org/v1"
			);
		}
	}

	@Nested
	class ExtractReader {

		@Test
		void extractsFromRdfReaderAwareProxy() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			// Should not throw — extracts reader via RdfReaderAware
			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
					new MultivaluedHashMap<>(), output);

			assertThat(output.size()).isGreaterThan(0);
		}

		@Test
		void extractsFromNonReaderAwareProxy() throws Exception {
			// Create a proxy that doesn't implement RdfReaderAware
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(PRED_NAME), "Bob")
					.build();
			var rdfReader = new RdfReader(model, VF.createIRI(SUBJECT));
			var proxy = rdfReader.as(NonReaderAwareProxy.class);
			var output = new ByteArrayOutputStream();

			// Should fall back to RdfReader.fromProxy()
			writer.writeTo(proxy, NonReaderAwareProxy.class, NonReaderAwareProxy.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
					new MultivaluedHashMap<>(), output);

			var turtle = output.toString(StandardCharsets.UTF_8);
			assertThat(turtle).contains("\"Bob\"");
		}

		@Test
		void throwsWhenEntityHasNoRdfInterface() {
			var entity = "plain string";
			var output = new ByteArrayOutputStream();

			assertThatThrownBy(() -> writer.writeTo(entity, String.class, String.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
					new MultivaluedHashMap<>(), output))
					.isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("No @Rdf interface found on");
		}

		@Test
		void throwsWhenEntityIsNotProxyAndNotRdfReaderAware() {
			// Create an anonymous implementation of NonReaderAwareProxy that is NOT a dynamic proxy
			var entity = new NonReaderAwareProxy() {
				@Override public String getId() { return "test"; }
			};
			var output = new ByteArrayOutputStream();

			assertThatThrownBy(() -> writer.writeTo(entity, entity.getClass(), NonReaderAwareProxy.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
					new MultivaluedHashMap<>(), output))
					.isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("Cannot extract RdfReader from entity");
		}
	}
}
