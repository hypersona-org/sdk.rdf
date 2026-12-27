package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.hypersona.sdk.rdf.DocumentLoaderHelper;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.apicatalog.jsonld.flattening.NodeMap;
import com.apicatalog.jsonld.flattening.NodeMapBuilder;
import com.apicatalog.jsonld.processor.Expander;
import com.apicatalog.jsonld.runtime.Execution;

/**
 * Holds {@link JsonLdToRdfConverter} against Titanium JSON-LD 1.7.0, which read the documents people stored up to SDK
 * 4.9.0: the same statements in the same order, or the same error.
 */
class JsonLdToRdfEquivalenceTest {

	private final JsonLdToRdfConverter converter = new JsonLdToRdfConverter(DocumentLoaderHelper.createTestInstance());

	static Stream<Long> seeds() {
		return IntStream.range(0, 2_000).mapToObj(Long::valueOf);
	}

	@ParameterizedTest
	@MethodSource("seeds")
	void readsWhatTitanium17Read(long seed) {
		var json = new RandomDocument(new Random(seed)).document().toString();

		assertThat(read(json)).as(json).isEqualTo(Titanium17Reference.toRdf(json));
	}

	/**
	 * The order can differ here: Titanium 2 gathers the types of a node that names them in more than one place, such as
	 * in a {@code @nest}, in a set without an order.
	 */
	@ParameterizedTest
	@MethodSource("seeds")
	void readsWhatTitanium17ReadWithAnyKindOfTerm(long seed) {
		var json = new RandomTermsDocument(new Random(seed)).readable();

		assertThat(statements(json)).as(json)
				.containsExactlyInAnyOrderElementsOf((List<?>) Titanium17Reference.toRdf(json));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{\"@context\":{\"g\":{\"@id\":\"https://e/g\",\"@container\":\"@graph\"}},\"g\":\"value\"}",
			"{\"@context\":{\"g\":{\"@id\":\"https://e/g\",\"@container\":\"@graph\"}},\"g\":{\"@list\":[1]}}",
			"{\"@context\":{\"nothing\":null},\"nothing\":1,\"https://e/p\":1}",
			"{\"@type\":[\"@foo\"],\"https://e/p\":1}", "{\"https://e/p\":{\"@set\":[null]}}"
	})
	void readsWhatSaysNothingAsTitanium17Did(String json) {
		assertThat(read(json)).as(json).isEqualTo(Titanium17Reference.toRdf(json));
	}

	/**
	 * The malformed documents Titanium 2.0.1 is known to read in another way than 1.7, as docs/jsonld.md tells. When one
	 * of these fails after an update of Titanium, take it off both lists if the two now agree.
	 */
	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
			{"@type":"@foo","https://e/p":1}                                | 1 | refused
			{"@context":{"t":null},"@type":"t","https://e/p":1}             | 1 | refused
			{"https://e/p":{"@type":"@foo"}}                                | 1 | 0
			{"https://e/p":{"@value":"x","@type":"@foo"}}                   | 1 | 0
			{"https://e/p":{"@set":null}}                                   | 0 | 1
			{"https://e/p":{"@set":{"@value":null}}}                        | 0 | 1
			{"@context":{"t":null},"@id":"t","https://e/p":1}               | 0 | refused
			{"@id":"@foo","https://e/p":{"@list":null}}                     | 0 | refused
			{"@id":"@foo","https://e/p":{"@graph":{}}}                      | 0 | refused
			""")
	void readsTheseMalformedDocumentsInAnotherWay(String json, int before, String now) {
		assertThat((List<?>) Titanium17Reference.toRdf(json)).hasSize(before);
		if (now.equals("refused")) {
			assertThatThrownBy(() -> statements(json)).isInstanceOf(JsonLdException.class);
		} else {
			assertThat(statements(json)).hasSize(Integer.parseInt(now));
		}
	}

	/**
	 * Titanium 2.0.1 keeps the terms of a type one level too deep in a map: the address has no type, so {@code street}
	 * has no meaning there. This document is not malformed. When it fails after an update of Titanium, take it off here
	 * and off docs/jsonld.md if the two now agree.
	 */
	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
			@index | {"one":{"@type":"House","address":{"street":"Main"}}}
			@id    | {"https://e/one":{"@type":"House","address":{"street":"Main"}}}
			@type  | {"https://e/Home":{"@type":"House","address":{"street":"Main"}}}
			""")
	void keepsTheTermsOfATypeOneLevelTooDeepInAMap(String container, String rooms) {
		var json = """
				{"@context": {"rooms": {"@id": "https://e/rooms", "@container": "%s"},
				  "House": {"@id": "https://e/House",
				    "@context": {"street": "https://e/street", "address": "https://e/address"}}},
				 "rooms": %s}""".formatted(container, rooms);

		var before = (List<?>) Titanium17Reference.toRdf(json);

		assertThat(before).isNotEmpty().noneMatch(statement -> statement.toString().contains("https://e/street"));
		assertThat(statements(json)).hasSize(before.size() + 1)
				.anyMatch(statement -> statement.toString().contains("https://e/street"));
	}

	/** Each of these was read or refused at once by 1.7. A number of a few characters must not take longer now. */
	@ParameterizedTest
	@ValueSource(strings = {"1e-100000000", "-1e-999999999", "123.456e-100000000", "0e-100000000", "0e100000000"})
	@Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
	void readsATinyNumberAtOnce(String number) {
		assertThat(new JsonLdToRdfConverter(null).toRdf4jModel("{\"https://e/p\": %s}".formatted(number)))
				.singleElement().extracting(statement -> statement.getObject().stringValue()).isEqualTo("0");
	}

	/** {@link LinearNodeMapBuilder} is a faster copy of Titanium's own builder, so both make the same node map. */
	@ParameterizedTest
	@MethodSource("seeds")
	void buildsTitaniumsNodeMap(long seed) throws Exception {
		var json = new RandomDocument(new Random(seed)).document().toString();
		var options = JsonLdToRdfConverter.options(DocumentLoaderHelper.createTestInstance());
		var expanded = Expander.expand(JsonLdDocuments.read(new StringReader(json)), options, Execution.create(options));

		assertThat(nodeMap(() -> LinearNodeMapBuilder.build(expanded))).as(json)
				.isEqualTo(nodeMap(() -> new NodeMapBuilder(expanded, new NodeMap()).build()));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"0", "-0", "-0.0", "0.0", "1.0", "10", "1E1", "1.5E1", "1E20", "1E21", "-1E21", "1.0E-7", "123.456",
			"999999999999999999999", "1000000000000000000000", "9007199254740993", "9223372036854775807",
			"9223372036854775808", "-9223372036854775809", "123456789012345678901234567890", "0.1234567890123456789",
			"1E400", "true", "false", "null", "\"\"", "{\"@value\":5,\"@type\":\"http://www.w3.org/2001/XMLSchema#double\"}",
			"{\"@value\":5,\"@type\":\"http://www.w3.org/2001/XMLSchema#float\"}",
			"{\"@value\":5.5,\"@type\":\"http://www.w3.org/2001/XMLSchema#integer\"}",
			"{\"@value\":5.5,\"@type\":\"http://www.w3.org/2001/XMLSchema#decimal\"}",
			"{\"@value\":true,\"@type\":\"http://www.w3.org/2001/XMLSchema#string\"}",
			"{\"@value\":\"01\",\"@type\":\"http://www.w3.org/2001/XMLSchema#integer\"}",
			"{\"@value\":\"x\",\"@type\":\"relative\"}", "{\"@value\":\"x\",\"@type\":\"_:b\"}",
			"{\"@value\":\"x\",\"@language\":\"nl-BE\"}", "{\"@value\":\"x\",\"@language\":\"EN\"}",
			"{\"@value\":\"x\",\"@language\":\"not a tag\"}", "{\"@value\":\"x\",\"@language\":null}",
			"{\"@value\":\"x\",\"@language\":\"zh-Hant-TW\",\"@direction\":\"ltr\"}",
			"{\"@value\":null,\"@type\":\"@json\"}", "{\"@value\":\"text\",\"@type\":\"@json\"}",
			"{\"@value\":[1.0,1E2,0.1,12345678901234567890,1E30,\"\\u20ac\\n\",{\"b\":null,\"a\":true}],\"@type\":\"@json\"}",
			"{\"@value\":{},\"@type\":\"@json\"}", "{\"@list\":[]}", "{\"@list\":[[1,[2,3]],[],{\"@id\":\"https://e/n\"}]}",
			"{\"@id\":\"relative\"}", "{\"@id\":null}", "{\"@id\":\"_:x y\"}", "{\"@id\":\"https://e/a b\"}",
			"{\"@id\":\"https://e/\u00e9\"}", "{\"@type\":[\"https://e/T\",\"relative\",\"_:t\"]}", "{\"@set\":[1,1]}"
	})
	void readsAValueAsTitanium17Did(String value) {
		var json = "{\"@id\":\"https://e/a\",\"https://e/p\":" + value + "}";

		assertThat(read(json)).as(json).isEqualTo(Titanium17Reference.toRdf(json));
	}

	static Stream<Arguments> duplicatesAfterManyValues() {
		return Stream.of(
				Arguments.of("language value, keys reordered", "{\"@value\":\"x\",\"@language\":\"en\"},{\"@language\":\"en\",\"@value\":\"x\"}"),
				Arguments.of("language value, same key order", "{\"@value\":\"x\",\"@language\":\"en\"},{\"@value\":\"x\",\"@language\":\"en\"}"),
				Arguments.of("@json value, keys reordered", "{\"@value\":{\"a\":1,\"b\":{\"c\":2,\"d\":[3,4]}},\"@type\":\"@json\"},{\"@type\":\"@json\",\"@value\":{\"b\":{\"d\":[3,4],\"c\":2},\"a\":1}}"),
				Arguments.of("@json true, false and null, keys reordered", "{\"@value\":{\"t\":true,\"f\":false,\"n\":null},\"@type\":\"@json\"},{\"@type\":\"@json\",\"@value\":{\"n\":null,\"f\":false,\"t\":true}}"),
				Arguments.of("@json array order kept", "{\"@value\":[1,2],\"@type\":\"@json\"},{\"@value\":[2,1],\"@type\":\"@json\"}"),
				Arguments.of("direction, keys reordered", "{\"@value\":\"x\",\"@language\":\"en\",\"@direction\":\"rtl\"},{\"@direction\":\"rtl\",\"@value\":\"x\",\"@language\":\"en\"}"),
				Arguments.of("typed value, keys reordered", "{\"@value\":\"x\",\"@type\":\"https://e/D\"},{\"@type\":\"https://e/D\",\"@value\":\"x\"}"),
				Arguments.of("numbers of equal value and different scale", "1.0,1.00,1,1E0,10E-1,0.1E1,1.0"),
				Arguments.of("strings that escape alike", "\"a\\\"b\",\"a\\u0022b\",\"\\u00e9\",\"\u00e9\""),
				Arguments.of("node references", "{\"@id\":\"https://e/n\"},{\"@id\":\"https://e/n\"}"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("duplicatesAfterManyValues")
	void keepsTitaniumDuplicateChecksAfterManyValues(String name, String duplicates) {
		var json = "{\"@id\":\"https://e/a\",\"https://e/p\":[" + manyValues() + duplicates + "]}";

		assertThat(read(json)).as(json).isEqualTo(Titanium17Reference.toRdf(json));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("duplicatesAfterManyValues")
	void keepsTitaniumDuplicateChecksWithContextLanguage(String name, String duplicates) {
		var json = "{\"@context\":{\"@language\":\"en\",\"p\":\"https://e/p\"},\"@id\":\"https://e/a\",\"p\":[" + manyValues()
				+ "\"x\",{\"@language\":\"en\",\"@value\":\"x\"}," + duplicates + "]}";

		assertThat(read(json)).as(json).isEqualTo(Titanium17Reference.toRdf(json));
	}

	private static String manyValues() {
		var values = new StringBuilder();
		for (int i = 0; i < 17; i++) {
			values.append("\"v").append(i).append("\",");
		}
		return values.toString();
	}

	private Object read(String json) {
		try {
			return statements(json);
		} catch (JsonLdException e) {
			return ((com.apicatalog.jsonld.JsonLdException) e.getCause()).code().name();
		}
	}

	private List<Object> statements(String json) {
		var statements = new ArrayList<Object>();
		converter.toRdf4jModel(json, statement -> statements.add(Titanium17Reference.quad(statement)));
		return statements;
	}

	private static Object nodeMap(NodeMapSource source) {
		try {
			var nodes = source.build();
			var graphs = new TreeMap<String, Object>();
			for (var graph : nodes.graphs()) {
				var subjects = new TreeMap<String, Object>();
				for (var subject : nodes.subjects(graph)) {
					var properties = new TreeMap<String, Object>();
					for (var property : nodes.properties(graph, subject)) {
						properties.put(property, nodes.get(graph, subject, property));
					}
					subjects.put(subject, properties);
				}
				graphs.put(graph, subjects);
			}
			return comparable(graphs);
		} catch (com.apicatalog.jsonld.JsonLdException e) {
			return e.code();
		}
	}

	/** Titanium keeps some values as sets, so collections are compared as lists. */
	private static Object comparable(Object value) {
		return switch (value) {
			case Map<?, ?> map -> {
				var members = new TreeMap<String, Object>();
				map.forEach((key, member) -> members.put((String) key, comparable(member)));
				yield members;
			}
			case Collection<?> items -> {
				List<Object> list = new ArrayList<>();
				items.forEach(item -> list.add(comparable(item)));
				yield list;
			}
			case null, default -> value;
		};
	}

	@FunctionalInterface
	private interface NodeMapSource {
		NodeMap build() throws com.apicatalog.jsonld.JsonLdException;
	}
}
