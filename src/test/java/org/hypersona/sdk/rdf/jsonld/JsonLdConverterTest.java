package org.hypersona.sdk.rdf.jsonld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.hypersona.sdk.rdf.JsonLdHelper;

class JsonLdConverterTest {
    private ObjectMapper mapper = new ObjectMapper();
	private JsonLdConverter converter = JsonLdHelper.getJsonLdConverter();
	
	@Test
	void convertsEmptyStructure() throws JsonProcessingException {
		var result = toRdf(Map.of());
		assertNotNull(result);
		assertEquals(0, result.size());
	}
	
	@Test
	void convertsSimpleStructure() {
		var result = converter.toRdf4jModel("""
				{
				  "@context": [
				    "https://www.w3.org/2018/credentials/v1", 
				    "http://schema.org"
				  ],
				  "name": "Test Person"
				}
				""");
		assertNotNull(result);
		assertEquals(1, result.size());
	}
	
	@Test
	void convertsStructureWithContext() throws JsonProcessingException {
		var input = Map.of(
				"@context", List.of(Map.of(
    						"schema", "http://schema.org/",
    						"name", "schema:name",
    						"homepage", "schema:url",
    						"image", "schema:image"),
				        "https://www.w3.org/2018/credentials/v1"),
				"name", "Test person",
				"homepage", "https://test.person.org/",
				"image", "https://test.person.org/images/photo.png");
		
		var result = toRdf(input);
		
		assertNotNull(result);
		assertEquals(3, result.size());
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
		
		assertEquals(1, result.size());
		assertEquals("Test person", result.objects().iterator().next().stringValue());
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
		
		assertEquals(2, result.size());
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
		
		assertEquals(1, result.size());
		var obj = result.objects().iterator().next();
		assertTrue(obj.isLiteral());
	}

	private Model toRdf(Map<?,?> map) throws JsonProcessingException {
		return converter.toRdf4jModel(mapper.writeValueAsString(map));
	}
}
