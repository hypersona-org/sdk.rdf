package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.eclipse.rdf4j.model.Statement;
import org.hypersona.sdk.rdf.DocumentLoaderHelper;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdOptions;
import com.apicatalog.jsonld.JsonLdOptions.RdfDirection;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.processor.ToRdfProcessor;
import com.apicatalog.rdf.api.RdfQuadConsumer;
import com.apicatalog.rdf.primitive.flow.QuadAcceptor;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;

import jakarta.json.Json;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonValue;

class JsonLdToRdfEquivalenceTest {

	private static final DocumentLoader LOADER = DocumentLoaderHelper.createTestInstance();

	private final JsonLdToRdfConverter converter = new JsonLdToRdfConverter(LOADER);

	static Stream<Long> seeds() {
		return IntStream.range(0, 1_000).mapToObj(Long::valueOf);
	}

	@ParameterizedTest
	@MethodSource("seeds")
	void matchesTitaniumToRdf(long seed) {
		var json = new RandomDocument(new Random(seed)).document().toString();

		assertThat(convert(json)).as(json).isEqualTo(titanium(json));
	}

	@ParameterizedTest
	@MethodSource("seeds")
	void producesTitaniumQuads(long seed) {
		var json = new RandomDocument(new Random(seed)).document().toString();
		var direction = direction(seed);

		assertThat(quads(true, json, direction)).as(json).isEqualTo(quads(false, json, direction));
	}

	static Stream<Arguments> duplicatesAfterManyValues() {
		return Stream.of(
				Arguments.of("language value, keys reordered", "{\"@value\":\"x\",\"@language\":\"en\"},{\"@language\":\"en\",\"@value\":\"x\"}", null),
				Arguments.of("language value, same key order", "{\"@value\":\"x\",\"@language\":\"en\"},{\"@value\":\"x\",\"@language\":\"en\"}", null),
				Arguments.of("@json value, keys reordered", "{\"@value\":{\"a\":1,\"b\":{\"c\":2,\"d\":[3,4]}},\"@type\":\"@json\"},{\"@type\":\"@json\",\"@value\":{\"b\":{\"d\":[3,4],\"c\":2},\"a\":1}}", null),
				Arguments.of("@json true, false and null, keys reordered", "{\"@value\":{\"t\":true,\"f\":false,\"n\":null},\"@type\":\"@json\"},{\"@type\":\"@json\",\"@value\":{\"n\":null,\"f\":false,\"t\":true}}", null),
				Arguments.of("@json array order kept", "{\"@value\":[1,2],\"@type\":\"@json\"},{\"@value\":[2,1],\"@type\":\"@json\"}", null),
				Arguments.of("direction, keys reordered, compound literal", "{\"@value\":\"x\",\"@language\":\"en\",\"@direction\":\"rtl\"},{\"@direction\":\"rtl\",\"@value\":\"x\",\"@language\":\"en\"}", RdfDirection.COMPOUND_LITERAL),
				Arguments.of("direction, keys reordered, i18n datatype", "{\"@value\":\"x\",\"@language\":\"en\",\"@direction\":\"rtl\"},{\"@direction\":\"rtl\",\"@value\":\"x\",\"@language\":\"en\"}", RdfDirection.I18N_DATATYPE),
				Arguments.of("typed value, keys reordered", "{\"@value\":\"x\",\"@type\":\"https://e/D\"},{\"@type\":\"https://e/D\",\"@value\":\"x\"}", null),
				Arguments.of("numbers of equal value and different scale", "1.0,1.00,1,1E0,10E-1,0.1E1,1.0", null),
				Arguments.of("strings that escape alike", "\"a\\\"b\",\"a\\u0022b\",\"\\u00e9\",\"\u00e9\"", null),
				Arguments.of("node references", "{\"@id\":\"https://e/n\"},{\"@id\":\"https://e/n\"}", null));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("duplicatesAfterManyValues")
	void keepsTitaniumDuplicateChecksAfterManyValues(String name, String duplicates, RdfDirection direction) {
		var json = "{\"@id\":\"https://e/a\",\"https://e/p\":[" + manyValues() + duplicates + "]}";

		assertThat(quads(true, json, direction)).as(json).isEqualTo(quads(false, json, direction));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("duplicatesAfterManyValues")
	void keepsTitaniumDuplicateChecksWithContextLanguage(String name, String duplicates, RdfDirection direction) {
		var json = "{\"@context\":{\"@language\":\"en\",\"p\":\"https://e/p\"},\"@id\":\"https://e/a\",\"p\":[" + manyValues()
				+ "\"x\",{\"@language\":\"en\",\"@value\":\"x\"}," + duplicates + "]}";

		assertThat(quads(true, json, direction)).as(json).isEqualTo(quads(false, json, direction));
	}

	private static String manyValues() {
		var values = new StringBuilder();
		for (int i = 0; i < 17; i++) {
			values.append("\"v").append(i).append("\",");
		}
		return values.toString();
	}

	private static RdfDirection direction(long seed) {
		return switch ((int) (seed % 3)) {
			case 1 -> RdfDirection.I18N_DATATYPE;
			case 2 -> RdfDirection.COMPOUND_LITERAL;
			default -> null;
		};
	}

	private static Object quads(boolean sdk, String json, RdfDirection direction) {
		var quads = new ArrayList<List<String>>();
		RdfQuadConsumer consumer = (subject, predicate, object, datatype, language, dir, graph) -> {
			quads.add(Arrays.asList(subject, predicate, object, datatype, language, dir, graph));
			return null;
		};
		try {
			var options = new JsonLdOptions(LOADER);
			options.setRdfDirection(direction);
			var document = JsonDocument.of(new StringReader(json));
			if (sdk) {
				JsonLdToRdfConverter.toRdf(consumer, document, options);
			} else {
				ToRdfProcessor.toRdf(consumer, document, options);
			}
			return quads;
		} catch (JsonLdError e) {
			return e.getCode();
		}
	}

	private Object convert(String json) {
		try {
			return new ArrayList<>(converter.toRdf4jModel(json));
		} catch (JsonLdException e) {
			return ((JsonLdError) e.getCause()).getCode();
		}
	}

	private static Object titanium(String json) {
		try {
			var dataset = new OrderedQuadDataset();
			JsonLd.toRdf(JsonDocument.of(new StringReader(json))).loader(LOADER).provide(new QuadAcceptor(dataset));
			return new ArrayList<Statement>(RdfUtils.toModel(dataset));
		} catch (JsonLdError e) {
			return e.getCode();
		}
	}

	private record RandomDocument(Random random) {

		private static final String E = "https://e/";

		JsonValue document() {
			var nodes = Json.createArrayBuilder();
			for (int i = 0, n = 1 + random.nextInt(4); i < n; i++) {
				nodes.add(node(3));
			}
			if (random.nextInt(4) == 0) {
				var context = Json.createObjectBuilder().add("@vocab", E + "v/");
				if (random.nextBoolean()) {
					context.add("@language", language());
				}
				if (random.nextInt(4) == 0) {
					context.add("@direction", direction());
				}
				return Json.createObjectBuilder()
						.add("@context", context)
						.add("@graph", nodes)
						.build();
			}
			return nodes.build();
		}

		private JsonObjectBuilder node(int depth) {
			var node = Json.createObjectBuilder();
			if (random.nextInt(10) < 7) {
				node.add("@id", random.nextBoolean() ? E + "s" + random.nextInt(5) : "_:b" + random.nextInt(4));
			}
			var types = random.nextInt(10);
			if (types < 2) {
				node.add("@type", type());
			} else if (types < 4) {
				node.add("@type", Json.createArrayBuilder().add(type()).add(type()));
			}
			if (random.nextInt(20) == 0) {
				node.add("@index", "i" + random.nextInt(2));
			}
			for (int p = 0, n = random.nextInt(4); p < n; p++) {
				node.add(random.nextInt(8) == 0 ? "term" + random.nextInt(2) : E + "p" + random.nextInt(4), values(depth));
			}
			if (depth > 0 && random.nextInt(10) == 0) {
				node.add("@reverse", Json.createObjectBuilder().add(E + "r" + random.nextInt(2), node(depth - 1)));
			}
			if (depth > 0 && random.nextInt(12) == 0) {
				node.add("@graph", Json.createArrayBuilder().add(node(depth - 1)).add(node(depth - 1)));
			}
			if (depth > 0 && random.nextInt(20) == 0) {
				node.add("@included", Json.createArrayBuilder().add(node(depth - 1)));
			}
			return node;
		}

		private String type() {
			return random.nextInt(5) == 0 ? "_:t" + random.nextInt(2) : E + "T" + random.nextInt(4);
		}

		private JsonArrayBuilder values(int depth) {
			var values = Json.createArrayBuilder();
			for (int i = 0, n = random.nextInt(10) == 0 ? 40 : random.nextInt(5); i < n; i++) {
				values.add(value(depth));
			}
			return values;
		}

		private JsonValue value(int depth) {
			return switch (random.nextInt(depth > 0 ? 13 : 8)) {
				case 0 -> Json.createValue(random.nextInt(3));
				case 1 -> Json.createValue(random.nextInt(2) + 0.5);
				case 2 -> random.nextBoolean() ? JsonValue.TRUE : JsonValue.FALSE;
				case 3 -> Json.createValue("v" + random.nextInt(3));
				case 4 -> shuffled(Map.of("@value", Json.createValue("v" + random.nextInt(2)), "@type", Json.createValue(E + "D" + random.nextInt(2))));
				case 5 -> languageValue();
				case 6 -> Json.createObjectBuilder().add("@id", E + "s" + random.nextInt(5)).build();
				case 7 -> shuffled(Map.of("@value", shuffled(Map.of("k", Json.createValue(random.nextInt(2)), "j", shuffled(Map.of("a", JsonValue.TRUE, "b", Json.createValue(random.nextInt(2)))))), "@type", Json.createValue("@json")));
				case 8, 9 -> node(depth - 1).build();
				case 10 -> Json.createObjectBuilder().add("@list", values(depth - 1)).build();
				case 11 -> Json.createObjectBuilder().add("@set", values(depth - 1)).build();
				default -> values(depth - 1).build();
			};
		}

		private JsonValue languageValue() {
			if (random.nextBoolean()) {
				return shuffled(Map.of("@value", Json.createValue("v" + random.nextInt(2)), "@language", Json.createValue(language())));
			}
			return shuffled(Map.of("@value", Json.createValue("v" + random.nextInt(2)), "@language", Json.createValue(language()), "@direction", Json.createValue(direction())));
		}

		private String language() {
			return random.nextBoolean() ? "en" : "nl";
		}

		private String direction() {
			return random.nextBoolean() ? "ltr" : "rtl";
		}

		private JsonValue shuffled(Map<String, JsonValue> entries) {
			var keys = new ArrayList<>(entries.keySet());
			Collections.sort(keys);
			Collections.shuffle(keys, random);
			var object = Json.createObjectBuilder();
			keys.forEach(key -> object.add(key, entries.get(key)));
			return object.build();
		}
	}
}
