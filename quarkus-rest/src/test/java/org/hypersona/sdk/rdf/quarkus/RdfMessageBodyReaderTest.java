package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedHashMap;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.reader.RdfReader;
import org.hypersona.sdk.rdf.reader.RdfReaderAware;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Reader;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class RdfMessageBodyReaderTest {

	private static final String PRED_NAME = "urn:test:name";

	@Rdf
	interface TestPerson extends RdfReaderAware {
		@Id String getId();
		@Predicate(PRED_NAME) String getName();
		@Reader RdfReader getReader();
	}

	interface NotRdfType {
		String getName();
	}

	private final RdfBodyHandler bodyHandler = new RdfBodyHandler(
			new JsonLdToRdfConverter(null),
			new RdfToJsonLdConverter(null)
	);

	private final RdfMessageBodyReader reader = new RdfMessageBodyReader(bodyHandler);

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
