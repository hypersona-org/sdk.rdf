package org.hypersona.sdk.rdf.quarkus;

import jakarta.enterprise.inject.Instance;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedHashMap;
import org.hypersona.sdk.rdf.ContextUris;
import org.hypersona.sdk.rdf.DocumentLoaderHelper;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.hypersona.sdk.rdf.proxy.RdfProxyAware;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.JsonLdContext;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.eclipse.rdf4j.rio.Rio;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hypersona.sdk.rdf.ModelAssert.assertThatModel;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RdfMessageBodyWriterTest {

	private static final String SUBJECT = "urn:test:person1";
	private static final String PRED_NAME = "urn:test:name";

	private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

	@Rdf
	interface TestPerson extends RdfProxyAware {
		@Id String getId();
		@Predicate(PRED_NAME) String getName();
	}

	@Rdf
	interface NonReaderAwareProxy {
		@Id String getId();
	}

	interface NotRdfType {
		String getValue();
	}

	private final RdfBodyHandler bodyHandler = new RdfBodyHandler(
			new JsonLdToRdfConverter(null),
			new RdfToJsonLdConverter(null)
	);

	@SuppressWarnings("unchecked")
	private static Instance<JsonLdContextResolver> noResolverInstance() {
		Instance<JsonLdContextResolver> noResolver = mock(Instance.class);
		when(noResolver.isUnsatisfied()).thenReturn(true);
		return noResolver;
	}

	private static RdfQuarkusConfig defaultConfig() {
		var config = mock(RdfQuarkusConfig.class);
		when(config.jsonLdAliases()).thenReturn(Optional.empty());
		return config;
	}

	private static RdfQuarkusConfig aliasConfig(String... aliases) {
		var config = mock(RdfQuarkusConfig.class);
		when(config.jsonLdAliases()).thenReturn(Optional.of(java.util.List.of(aliases)));
		return config;
	}

	private final RdfMessageBodyWriter writer = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), defaultConfig());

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

		var rdfProxy = new RdfProxy(model, VF.createIRI(SUBJECT));
		return rdfProxy.as(TestPerson.class);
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

		void returnsTrueForConfiguredAlias() {
			var aliasWriter = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(),
					aliasConfig("application/lws+json"));
			var proxy = createTestProxy();
			assertThat(aliasWriter.isWriteable(proxy.getClass(), TestPerson.class,
					new Annotation[0], MediaType.valueOf("application/lws+json"))).isTrue();
		}

		@Test
		void returnsFalseForUnknownTypeWithoutAlias() {
			var proxy = createTestProxy();
			assertThat(writer.isWriteable(proxy.getClass(), TestPerson.class,
					new Annotation[0], MediaType.valueOf("application/lws+json"))).isFalse();
		}

		@Test
		void returnsTrueForApplicationJsonWhenConfigured() {
			var aliasWriter = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(),
					aliasConfig("application/json"));
			var proxy = createTestProxy();
			assertThat(aliasWriter.isWriteable(proxy.getClass(), TestPerson.class,
					new Annotation[0], MediaType.APPLICATION_JSON_TYPE)).isTrue();
		}

		@Test
		void returnsFalseForApplicationJsonWithoutAlias() {
			var proxy = createTestProxy();
			assertThat(writer.isWriteable(proxy.getClass(), TestPerson.class,
					new Annotation[0], MediaType.APPLICATION_JSON_TYPE)).isFalse();
		}

		@Test
		void returnsTrueForRdfProxyWhenMediaTypeIsNull() {
			var proxy = createTestProxy();
			assertThat(writer.isWriteable(proxy.getClass(), TestPerson.class,
					new Annotation[0], null)).isTrue();
		}

		@Test
		void returnsTrueForApplicationJsonWithCharsetParamWhenAliasConfigured() {
			var aliasWriter = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(),
					aliasConfig("application/json"));
			var proxy = createTestProxy();
			var jsonWithCharset = new MediaType("application", "json", "UTF-8");
			assertThat(aliasWriter.isWriteable(proxy.getClass(), TestPerson.class,
					new Annotation[0], jsonWithCharset)).isTrue();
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

			var model = parseRdf(output.toByteArray(), RDFFormat.TURTLE);
			assertThatModel(model)
					.hasSize(1)
					.hasSubject(SUBJECT)
					.hasPredicate(PRED_NAME)
					.hasObjectLiteral("Alice");
		}

		@Test
		void writesProxyAsNQuads() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_N_QUADS_TYPE,
					new MultivaluedHashMap<>(), output);

			var model = parseRdf(output.toByteArray(), RDFFormat.NQUADS);
			assertThatModel(model)
					.hasSize(1)
					.hasSubject(SUBJECT)
					.hasObjectLiteral("Alice");
		}

		@Test
		void writesProxyAsRdfXml() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_RDF_XML_TYPE,
					new MultivaluedHashMap<>(), output);

			var model = parseRdf(output.toByteArray(), RDFFormat.RDFXML);
			assertThatModel(model)
					.hasSize(1)
					.hasSubject(SUBJECT)
					.hasObjectLiteral("Alice");
		}

		@Test
		void writesJsonLdForLwsJsonAlias() throws Exception {
			var aliasWriter = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(),
					aliasConfig("application/lws+json"));
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			aliasWriter.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], MediaType.valueOf("application/lws+json"),
					new MultivaluedHashMap<>(), output);

			var expected = parseJson("""
					{"@id":"urn:test:person1","urn:test:name":"Alice"}
					""");
			assertThat(parseJson(output.toString(StandardCharsets.UTF_8))).isEqualTo(expected);
		}

		@Test
		void writesJsonLdForApplicationJsonAlias() throws Exception {
			var aliasWriter = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(),
					aliasConfig("application/json"));
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			aliasWriter.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], MediaType.APPLICATION_JSON_TYPE,
					new MultivaluedHashMap<>(), output);

			var expected = parseJson("""
					{"@id":"urn:test:person1","urn:test:name":"Alice"}
					""");
			assertThat(parseJson(output.toString(StandardCharsets.UTF_8))).isEqualTo(expected);
		}

		@Test
		void writesProxyAsJsonLd() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					new MultivaluedHashMap<>(), output);

			var expected = parseJson("""
					{"@id":"urn:test:person1","urn:test:name":"Alice"}
					""");
			assertThat(parseJson(output.toString(StandardCharsets.UTF_8))).isEqualTo(expected);
		}

		@Test
		void writesProxyAsJsonLdForApplicationJsonAlias() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();
			var aliasWriter = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(),
					aliasConfig("application/json"));

			aliasWriter.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], MediaType.APPLICATION_JSON_TYPE,
					new MultivaluedHashMap<>(), output);

			var expected = parseJson("""
					{"@id":"urn:test:person1","urn:test:name":"Alice"}
					""");
			assertThat(parseJson(output.toString(StandardCharsets.UTF_8))).isEqualTo(expected);
		}
	}

	@Nested
	class NativeTypes {

		private static final String PRED_SIZE = "urn:test:size";

		private Object createSizedProxy() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(PRED_SIZE), VF.createLiteral("47", org.eclipse.rdf4j.model.vocabulary.XSD.INTEGER))
					.build();
			return new RdfProxy(model, VF.createIRI(SUBJECT)).as(TestPerson.class);
		}

		private String write(RdfMessageBodyWriter w, MediaType mediaType) throws Exception {
			var output = new ByteArrayOutputStream();
			w.writeTo(createSizedProxy(), TestPerson.class, TestPerson.class,
					new Annotation[0], mediaType, new MultivaluedHashMap<>(), output);
			return output.toString(StandardCharsets.UTF_8);
		}

		@Test
		void shouldKeepTypedLiteralWhenNativeTypesDisabled() throws Exception {
			// given
			var w = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), defaultConfig());

			// when
			var json = parseJson(write(w, RdfMediaTypes.APPLICATION_LD_JSON_TYPE));

			// then
			assertThat(json.getJsonObject(PRED_SIZE)).isEqualTo(parseJson("""
					{"@value":"47","@type":"http://www.w3.org/2001/XMLSchema#integer"}
					"""));
		}

		@Test
		void shouldWriteJsonNumberWhenNativeTypesEnabled() throws Exception {
			// given
			var config = aliasConfig("application/lws+json");
			when(config.jsonLdNativeTypes()).thenReturn(true);
			var w = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), config);

			// when
			var json = parseJson(write(w, RdfMediaTypes.APPLICATION_LWS_JSON_TYPE));

			// then
			assertThat(json).containsEntry(PRED_SIZE, Json.createValue(47));
		}

		@Test
		void shouldWriteJsonLdForLdJsonWithProfileParameter() throws Exception {
			// given
			var config = defaultConfig();
			when(config.jsonLdNativeTypes()).thenReturn(true);
			var w = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), config);
			var withProfile = MediaType.valueOf("application/ld+json; profile=\"https://www.w3.org/ns/lws/v1\"");

			// when
			var writeable = w.isWriteable(createSizedProxy().getClass(), TestPerson.class, new Annotation[0], withProfile);
			var json = parseJson(write(w, withProfile));

			// then
			assertThat(writeable).isTrue();
			assertThat(json).containsEntry(PRED_SIZE, Json.createValue(47));
		}
	}

	@Nested
	class ContextResolution {

		private static final String SCHEMA_NAME = "http://schema.org/name";

		private final RdfBodyHandler contextAwareHandler = new RdfBodyHandler(
				new JsonLdToRdfConverter(DocumentLoaderHelper.createTestInstance()),
				new RdfToJsonLdConverter(DocumentLoaderHelper.createTestInstance())
		);

		@Rdf
		@JsonLdContext(ContextUris.SCHEMA_ORG)
		interface SchemaOrgPerson extends RdfProxyAware {
			@Id String getId();
			@Predicate(SCHEMA_NAME) String getName();
			}

		private SchemaOrgPerson createSchemaOrgProxy() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(SCHEMA_NAME), "Alice")
					.build();
			var rdfProxy = new RdfProxy(model, VF.createIRI(SUBJECT));
			return rdfProxy.as(SchemaOrgPerson.class);
		}

		private JsonObject writeAsJsonLd(RdfMessageBodyWriter w, Object proxy, Class<?> type) throws Exception {
			var output = new ByteArrayOutputStream();
			w.writeTo(proxy, type, type,
					new Annotation[0], RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					new MultivaluedHashMap<>(), output);
			return parseJson(output.toString(StandardCharsets.UTF_8));
		}

		private static final JsonObject EXPECTED_COMPACTED = parseJson("""
				{"id":"urn:test:person1","name":"Alice","@context":"http://schema.org"}
				""");

		private static final JsonObject EXPECTED_EXPANDED = parseJson("""
				{"@id":"urn:test:person1","urn:test:name":"Alice"}
				""");

		@Test
		void annotationContextFramesJsonLdWithShortKeys() throws Exception {
			var writerWithContext = new RdfMessageBodyWriter(contextAwareHandler, noResolverInstance(), defaultConfig());
			var proxy = createSchemaOrgProxy();

			var json = writeAsJsonLd(writerWithContext, proxy, SchemaOrgPerson.class);

			assertThat(json).isEqualTo(EXPECTED_COMPACTED);
		}

		@Test
		void resolverOverridesAnnotationContext() throws Exception {
			JsonLdContextResolver mockResolver = rdfType -> new String[]{ContextUris.SCHEMA_ORG};
			@SuppressWarnings("unchecked")
			Instance<JsonLdContextResolver> resolverInstance = mock(Instance.class);
			when(resolverInstance.isUnsatisfied()).thenReturn(false);
			when(resolverInstance.get()).thenReturn(mockResolver);
			var writerWithResolver = new RdfMessageBodyWriter(contextAwareHandler, resolverInstance, defaultConfig());
			var proxy = createSchemaOrgProxy();

			var json = writeAsJsonLd(writerWithResolver, proxy, SchemaOrgPerson.class);

			assertThat(json).isEqualTo(EXPECTED_COMPACTED);
		}

		@Test
		void resolverReturningNullFallsBackToAnnotation() throws Exception {
			JsonLdContextResolver nullReturningResolver = rdfType -> null;
			@SuppressWarnings("unchecked")
			Instance<JsonLdContextResolver> nullResolverInstance = mock(Instance.class);
			when(nullResolverInstance.isUnsatisfied()).thenReturn(false);
			when(nullResolverInstance.get()).thenReturn(nullReturningResolver);
			var writerWithNullResolver = new RdfMessageBodyWriter(contextAwareHandler, nullResolverInstance, defaultConfig());
			var proxy = createSchemaOrgProxy();

			var json = writeAsJsonLd(writerWithNullResolver, proxy, SchemaOrgPerson.class);

			assertThat(json).isEqualTo(EXPECTED_COMPACTED);
		}

		@Test
		void noContextWritesExpandedJsonLd() throws Exception {
			var writerNoContext = new RdfMessageBodyWriter(contextAwareHandler, noResolverInstance(), defaultConfig());
			var proxy = createTestProxy();

			var json = writeAsJsonLd(writerNoContext, proxy, TestPerson.class);

			assertThat(json).isEqualTo(EXPECTED_EXPANDED);
		}
	}

	@Nested
	class ExtractReader {

		@Test
		void extractsFromRdfProxyAwareProxy() throws Exception {
			var proxy = createTestProxy();
			var output = new ByteArrayOutputStream();

			// Should not throw — extracts reader via RdfProxyAware
			writer.writeTo(proxy, TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
					new MultivaluedHashMap<>(), output);

			assertThat(output.size()).isGreaterThan(0);
		}

		@Test
		void extractsFromNonReaderAwareProxy() throws Exception {
			// Create a proxy that doesn't implement RdfProxyAware
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(PRED_NAME), "Bob")
					.build();
			var rdfReader = new RdfProxy(model, VF.createIRI(SUBJECT));
			var proxy = rdfReader.as(NonReaderAwareProxy.class);
			var output = new ByteArrayOutputStream();

			// Should fall back to RdfProxy.fromProxy()
			writer.writeTo(proxy, NonReaderAwareProxy.class, NonReaderAwareProxy.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
					new MultivaluedHashMap<>(), output);

			var parsed = parseRdf(output.toByteArray(), RDFFormat.TURTLE);
			assertThatModel(parsed).hasSize(1).hasObjectLiteral("Bob");
		}

		@Test
		void throwsWhenEntityHasNoRdfInterface() {
			var entity = "plain string";
			var output = new ByteArrayOutputStream();
			var annotations = new Annotation[0];
			var headers = new MultivaluedHashMap<String, Object>();

			assertThatThrownBy(() -> writer.writeTo(entity, String.class, String.class,
					annotations, RdfMediaTypes.TEXT_TURTLE_TYPE, headers, output))
					.isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("No @Rdf interface found on");
		}

		@Test
		void throwsWhenEntityIsNotProxyAndNotRdfProxyAware() {
			// Create an anonymous implementation of NonReaderAwareProxy that is NOT a dynamic proxy
			NonReaderAwareProxy entity = () -> "test";
			var output = new ByteArrayOutputStream();
			var type = entity.getClass();
			var annotations = new Annotation[0];
			var headers = new MultivaluedHashMap<String, Object>();

			assertThatThrownBy(() -> writer.writeTo(entity, type, NonReaderAwareProxy.class,
					annotations, RdfMediaTypes.TEXT_TURTLE_TYPE, headers, output))
					.isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("Cannot extract RdfProxy from entity");
		}
	}

	@Nested
	class FrameResolution {

		private static final String PRED_EXTRA = "urn:test:extra";

		@SuppressWarnings("unchecked")
		private Instance<JsonLdFrameResolver> frameResolverInstance(JsonLdFrameResolver resolver) {
			Instance<JsonLdFrameResolver> instance = mock(Instance.class);
			when(instance.isUnsatisfied()).thenReturn(false);
			when(instance.get()).thenReturn(resolver);
			return instance;
		}

		private String write(RdfMessageBodyWriter w, MediaType mediaType) throws Exception {
			var output = new ByteArrayOutputStream();
			w.writeTo(createTestProxy(), TestPerson.class, TestPerson.class,
					new Annotation[0], mediaType, new MultivaluedHashMap<>(), output);
			return output.toString(StandardCharsets.UTF_8);
		}

		@Test
		void shouldFrameWithResolvedFrameWhenPresent() throws Exception {
			// given
			JsonLdFrameResolver resolver = (rdfType, model, context) -> Optional.of(Json.createObjectBuilder()
					.add("@id", SUBJECT)
					.add(PRED_EXTRA, Json.createObjectBuilder().add("@default", "none"))
					.build());
			var w = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), frameResolverInstance(resolver),
					defaultConfig());

			// when
			var json = parseJson(write(w, RdfMediaTypes.APPLICATION_LD_JSON_TYPE));

			// then
			assertThat(json.getString("@id")).isEqualTo(SUBJECT);
			assertThat(json.getString(PRED_NAME)).isEqualTo("Alice");
			assertThat(json.getString(PRED_EXTRA)).isEqualTo("none");
		}

		@Test
		void shouldRejectResolverReturningNull() {
			// given: a resolver breaking its contract (it must return an Optional, never null)
			JsonLdFrameResolver resolver = (rdfType, model, context) -> null;
			var w = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), frameResolverInstance(resolver),
					defaultConfig());

			// when / then
			assertThatThrownBy(() -> write(w, RdfMediaTypes.APPLICATION_LD_JSON_TYPE))
					.isInstanceOf(NullPointerException.class)
					.hasMessageContaining("JsonLdFrameResolver");
		}

		@Test
		void shouldPassRdfTypeModelAndResolvedContextToResolver() throws Exception {
			// given
			var calls = new java.util.ArrayList<Object[]>();
			JsonLdFrameResolver resolver = (rdfType, model, context) -> {
				calls.add(new Object[]{rdfType, model, context});
				return Optional.empty();
			};
			JsonLdContextResolver contextResolver = rdfType -> new String[]{"urn:ctx:a", "urn:ctx:b"};
			@SuppressWarnings("unchecked")
			Instance<JsonLdContextResolver> contextInstance = mock(Instance.class);
			when(contextInstance.isUnsatisfied()).thenReturn(false);
			when(contextInstance.get()).thenReturn(contextResolver);
			var w = new RdfMessageBodyWriter(bodyHandler, contextInstance, frameResolverInstance(resolver),
					defaultConfig());

			// when
			try {
				write(w, RdfMediaTypes.APPLICATION_LD_JSON_TYPE);
			} catch (RdfBodyException _) {
				// the urn:ctx contexts cannot be loaded; only the resolver arguments matter here
			}

			// then
			assertThat(calls).hasSize(1);
			assertThat(calls.getFirst()[0]).isEqualTo(TestPerson.class);
			assertThat(((org.hypersona.sdk.rdf.ModelWithId) calls.getFirst()[1]).getIdResource())
					.isEqualTo(VF.createIRI(SUBJECT));
			assertThat(((RdfToJsonLdConverter.Context) calls.getFirst()[2]).asJson())
					.isEqualTo(Json.createArrayBuilder().add("urn:ctx:a").add("urn:ctx:b").build());
		}

		@Test
		void shouldUseGeneratedFrameWhenResolverReturnsEmpty() throws Exception {
			// given
			JsonLdFrameResolver resolver = (rdfType, model, context) -> Optional.empty();
			var w = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), frameResolverInstance(resolver),
					defaultConfig());

			// when
			var json = parseJson(write(w, RdfMediaTypes.APPLICATION_LD_JSON_TYPE));

			// then
			assertThat(json).isEqualTo(parseJson("""
					{"@id":"urn:test:person1","urn:test:name":"Alice"}
					"""));
		}

		@Test
		void shouldNotConsultResolverForNonJsonLdFormats() throws Exception {
			// given
			JsonLdFrameResolver resolver = (rdfType, model, context) -> {
				throw new AssertionError("frame resolver must not be called for Turtle");
			};
			var w = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), frameResolverInstance(resolver),
					defaultConfig());

			// when
			var turtle = write(w, RdfMediaTypes.TEXT_TURTLE_TYPE);

			// then
			assertThatModel(parseRdf(turtle.getBytes(StandardCharsets.UTF_8), RDFFormat.TURTLE))
					.hasSize(1).hasObjectLiteral("Alice");
		}
	}
}
