package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MultivaluedHashMap;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.proxy.RdfProxyAware;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import jakarta.ws.rs.core.MediaType;

import java.io.ByteArrayInputStream;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RdfMessageBodyReaderTest {

	private static final String PRED_NAME = "urn:test:name";

	@Rdf
	interface TestPerson extends RdfProxyAware {
		@Id String getId();
		@Predicate(PRED_NAME) String getName();
	}

	interface NotRdfType {
		String getName();
	}

	private final RdfBodyHandler bodyHandler = new RdfBodyHandler(
			new JsonLdToRdfConverter(null),
			new RdfToJsonLdConverter(null)
	);

	private static RdfQuarkusConfig defaultConfig() {
		var config = mock(RdfQuarkusConfig.class);
		when(config.jsonLdAliases()).thenReturn(Optional.empty());
		return config;
	}

	private static RdfQuarkusConfig aliasConfig(String... aliases) {
		var config = mock(RdfQuarkusConfig.class);
		when(config.jsonLdAliases()).thenReturn(Optional.of(List.of(aliases)));
		return config;
	}

	private final RdfMessageBodyReader reader = new RdfMessageBodyReader(bodyHandler, defaultConfig());

	@Nested
	class IsReadable {

		@Test
		void returnsTrueForRdfAnnotatedInterface() {
			assertThat(reader.isReadable(TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE)).isTrue();
		}

		@Test
		void returnsFalseForNonRdfType() {
			assertThat(reader.isReadable(NotRdfType.class, NotRdfType.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE)).isFalse();
		}

		@Test
		void returnsFalseForString() {
			assertThat(reader.isReadable(String.class, String.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE)).isFalse();
		}

		@Test
		void returnsTrueForConfiguredAlias() {
			var aliasReader = new RdfMessageBodyReader(bodyHandler, aliasConfig("application/lws+json"));
			assertThat(aliasReader.isReadable(TestPerson.class, TestPerson.class,
					new Annotation[0], MediaType.valueOf("application/lws+json"))).isTrue();
		}

		@Test
		void returnsFalseForUnknownTypeWithoutAlias() {
			assertThat(reader.isReadable(TestPerson.class, TestPerson.class,
					new Annotation[0], MediaType.valueOf("application/lws+json"))).isFalse();
		}

		@Test
		void returnsTrueForApplicationJsonWhenConfigured() {
			var aliasReader = new RdfMessageBodyReader(bodyHandler, aliasConfig("application/json"));
			assertThat(aliasReader.isReadable(TestPerson.class, TestPerson.class,
					new Annotation[0], MediaType.APPLICATION_JSON_TYPE)).isTrue();
		}
	}

	@Nested
	class ReadFrom {

		@Test
		void readsTurtleIntoProxy() throws Exception {
			var turtle = "<urn:test:person1> <urn:test:name> \"Alice\" .\n";
			var input = new ByteArrayInputStream(turtle.getBytes(StandardCharsets.UTF_8));

			var result = reader.readFrom(
					(Class) TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
					new MultivaluedHashMap<>(), input
			);

			assertThat(result).isInstanceOf(TestPerson.class);
			var person = (TestPerson) result;
			assertThat(person.getId()).isEqualTo("urn:test:person1");
			assertThat(person.getName()).isEqualTo("Alice");
		}

		@Test
		void readsNQuadsIntoProxy() throws Exception {
			var nquads = "<urn:test:person1> <urn:test:name> \"Bob\" .\n";
			var input = new ByteArrayInputStream(nquads.getBytes(StandardCharsets.UTF_8));

			var result = reader.readFrom(
					(Class) TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_N_QUADS_TYPE,
					new MultivaluedHashMap<>(), input
			);

			assertThat(result).isInstanceOf(TestPerson.class);
			var person = (TestPerson) result;
			assertThat(person.getName()).isEqualTo("Bob");
		}

		@Test
		void readsRdfXmlIntoProxy() throws Exception {
			var rdfXml = """
					<?xml version="1.0" encoding="UTF-8"?>
					<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
					  <rdf:Description rdf:about="urn:test:person1">
					    <name xmlns="urn:test:">Diana</name>
					  </rdf:Description>
					</rdf:RDF>
					""";
			var input = new ByteArrayInputStream(rdfXml.getBytes(StandardCharsets.UTF_8));

			var result = reader.readFrom(
					(Class) TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_RDF_XML_TYPE,
					new MultivaluedHashMap<>(), input
			);

			assertThat(result).isInstanceOf(TestPerson.class);
			var person = (TestPerson) result;
			assertThat(person.getName()).isEqualTo("Diana");
		}

		@Test
		void readsLwsJsonAliasAsJsonLd() throws Exception {
			var aliasReader = new RdfMessageBodyReader(bodyHandler, aliasConfig("application/lws+json"));
			var jsonLd = """
					{
					  "@id": "urn:test:person1",
					  "urn:test:name": "Eve"
					}
					""";
			var input = new ByteArrayInputStream(jsonLd.getBytes(StandardCharsets.UTF_8));

			var result = aliasReader.readFrom(
					(Class) TestPerson.class, TestPerson.class,
					new Annotation[0], MediaType.valueOf("application/lws+json"),
					new MultivaluedHashMap<>(), input
			);

			assertThat(result).isInstanceOf(TestPerson.class);
			assertThat(((TestPerson) result).getName()).isEqualTo("Eve");
		}

		@Test
		void readsApplicationJsonAliasAsJsonLd() throws Exception {
			var aliasReader = new RdfMessageBodyReader(bodyHandler, aliasConfig("application/json"));
			var jsonLd = """
					{
					  "@id": "urn:test:person1",
					  "urn:test:name": "Frank"
					}
					""";
			var input = new ByteArrayInputStream(jsonLd.getBytes(StandardCharsets.UTF_8));

			var result = aliasReader.readFrom(
					(Class) TestPerson.class, TestPerson.class,
					new Annotation[0], MediaType.APPLICATION_JSON_TYPE,
					new MultivaluedHashMap<>(), input
			);

			assertThat(result).isInstanceOf(TestPerson.class);
			assertThat(((TestPerson) result).getName()).isEqualTo("Frank");
		}

		@Test
		void readsJsonLdIntoProxy() throws Exception {
			var jsonLd = """
					{
					  "@id": "urn:test:person1",
					  "urn:test:name": "Charlie"
					}
					""";
			var input = new ByteArrayInputStream(jsonLd.getBytes(StandardCharsets.UTF_8));

			var result = reader.readFrom(
					(Class) TestPerson.class, TestPerson.class,
					new Annotation[0], RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					new MultivaluedHashMap<>(), input
			);

			assertThat(result).isInstanceOf(TestPerson.class);
			var person = (TestPerson) result;
			assertThat(person.getName()).isEqualTo("Charlie");
		}
	}
}
