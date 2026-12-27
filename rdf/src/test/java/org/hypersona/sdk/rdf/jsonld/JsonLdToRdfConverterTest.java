package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hypersona.sdk.rdf.ModelAssert.assertThatModel;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;


import org.hypersona.sdk.rdf.JsonLdHelper;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

class JsonLdToRdfConverterTest {
    private ObjectMapper mapper = new ObjectMapper();
	private JsonLdToRdfConverter converter = JsonLdHelper.getJsonLdToRdfConverter();
	
	@Test
	void convertsEmptyStructure() throws JacksonException {
		var result = toRdf(Map.of());
		assertThatModel(result).isEmpty();
	}
	
	@Test
	void convertsSimpleStructure() {
		var result = converter.toRdf4jModel("""
				{
				  "@context": [
				  	"http://schema.org",
				    "https://www.w3.org/ns/credentials/v2"
				  ],
				  "name": "Test Person"
				}
				""");
		assertThatModel(result).hasSize(1);
	}

	@Test
	void showsEachStatementBeforeItIsKept() {
		var statements = new ArrayList<Statement>();
		var result = converter.toRdf4jModel("""
				{
				  "@id": "https://example.com/a",
				  "https://example.com/name": ["Ada", {"@value": "Ada", "@language": "en"}],
				  "https://example.com/list": {"@list": [1, 2]},
				  "https://example.com/graph": {"@graph": {"@id": "https://example.com/b", "@type": "https://example.com/T"}}
				}
				""", statements::add);

		assertThatModel(result).hasSize(statements.size());
		assertEquals(1, statements.stream().filter(statement -> statement.getContext() != null).count());
		assertEquals(2, statements.stream().filter(statement -> statement.getObject().isLiteral()
				&& statement.getObject().stringValue().equals("Ada")).count());
	}

	@Test
	void stopsWithWhatTheCallerThrows() {
		var limit = new IllegalStateException("enough");
		var seen = new AtomicInteger();

		assertThatThrownBy(() -> converter.toRdf4jModel("""
				{"https://example.com/list": [1, 2, 3, 4, 5]}
				""", statement -> {
					if (seen.incrementAndGet() == 3) {
						throw limit;
					}
				})).isSameAs(limit);
		assertEquals(3, seen.get());
	}

	@Test
	void convertsStructureWithContext() throws JacksonException {
		var input = Map.of(
				"@context", List.of(Map.of(
    						"schema", "http://schema.org/",
    						"name", "schema:name",
    						"homepage", "schema:url",
    						"image", "schema:image"),
				        "https://www.w3.org/ns/credentials/v2"),
				"name", "Test person",
				"homepage", "https://test.person.org/",
				"image", "https://test.person.org/images/photo.png");
		
		var result = toRdf(input);
		
		assertThatModel(result).hasSize(3);
	}
	
	@Test
	void convertsJsonString() {
		var input = """
				{
				  "@context": [
				    "http://schema.org"
				  ],
				  "name": "Test person"
				}
				""";
		var result = converter.toRdf4jModel(input);
		
		assertThatModel(result)
				.hasSize(1)
				.hasObjectLiteral("Test person");
	}
	
	@Test
	void convertsLangStrings() {
		var input = """
				{
				  "@context": [
				    "http://schema.org"
				  ],
				  "@type": "Place",
				  "name": {
				    "@value": "Gent",
				    "@language": "nl"
				  }
				}
				""";
		var result = converter.toRdf4jModel(input);
		
		assertThatModel(result).hasSize(2);
		var name = result.filter(null, SimpleValueFactory.getInstance().createIRI("http://schema.org/name"), null).iterator().next();
		assertEquals(Optional.of("nl"), ((Literal)name.getObject()).getLanguage());
	}
	
	@ParameterizedTest
	@ValueSource(strings = {
			"{ \"@context\": [ { \"schema\": \"http://schema.org/\", \"homepage\": \"schema:url\" } ], \"homepage\": \"http://test-url.org\" }",
			"{ \"@context\": [ { \"schema\": \"http://schema.org/\" } ], \"schema:url\": \"http://test-url.org\" }",
			"{ \"@context\": { \"@vocab\": \"http://schema.org/\" }, \"url\": \"http://test-url.org\" }"
	})
	void urlsAsValues(String input) {
		var result = converter.toRdf4jModel(input);
		
		assertThatModel(result).hasSize(1)
				.hasObjectLiteral("http://test-url.org");
	}

	@Nested
	class TreeNodeConversion {

		@Test
		void convertsTreeNode() throws JacksonException {
			var json = """
					{
					  "@context": ["http://schema.org"],
					  "name": "TreeNode Person"
					}
					""";
			var treeNode = mapper.readTree(json);

			var result = converter.toRdf4jModel(treeNode);

			assertThatModel(result)
					.hasSize(1)
					.hasObjectLiteral("TreeNode Person");
		}
	}

	@Nested
	class LargeDocuments {

		@ParameterizedTest
		@CsvSource({
				"PLAIN, 100000, 100000",
				"NESTED, 100000, 100000",
				"LIST, 200000, 400001",
				"SAME_ID, 65536, 65536",
				"SHARED_NODE, 50000, 100000",
				"TYPES, 50000, 50000"
		})
		void convertInLinearTime(JsonLdToRdfScalingTest.Shape shape, int n, int triples) {
			var json = shape.document.apply(n);

			var result = assertTimeoutPreemptively(Duration.ofSeconds(10), () -> converter.toRdf4jModel(json));

			assertThatModel(result).hasSize(triples);
		}

		@ParameterizedTest
		@CsvSource({"PLAIN, 100000", "LIST, 100000", "SHARED_NODE, 50000", "TYPES, 50000"})
		void areWrittenInLinearTime(JsonLdToRdfScalingTest.Shape shape, int n) {
			var model = converter.toRdf4jModel(shape.document.apply(n));
			var writer = new RdfToJsonLdConverter(null);

			var written = assertTimeoutPreemptively(Duration.ofSeconds(10), () -> writer.expanded(model));

			assertThatModel(converter.toRdf4jModel(written.toString())).hasSize(model.size());
		}
	}

	@Nested
	class ErrorHandling {

		@Test
		void throwsJsonLdExceptionForInvalidJsonLdString() {
			assertThatThrownBy(() -> converter.toRdf4jModel("not valid json"))
					.isInstanceOf(JsonLdException.class)
					.hasMessageContaining("Unable to parse Json-LD");
		}

		@Test
		void throwsJsonLdExceptionForMalformedJsonLd() {
			// Valid JSON but structurally invalid JSON-LD
			var malformed = """
					{
					  "@context": { "@base": 42 },
					  "@id": "test"
					}
					""";
			assertThatThrownBy(() -> converter.toRdf4jModel(malformed))
					.isInstanceOf(JsonLdException.class)
					.hasMessageContaining("Unable to convert Json-LD to RDF");
		}
	}

	private Model toRdf(Map<?,?> map) throws JacksonException {
		return converter.toRdf4jModel(mapper.writeValueAsString(map));
	}
}
