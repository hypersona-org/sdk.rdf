package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.eclipse.rdf4j.model.Statement;
import org.hypersona.sdk.rdf.DocumentLoaderHelper;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.loader.DocumentLoader;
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
				return Json.createObjectBuilder()
						.add("@context", Json.createObjectBuilder().add("@vocab", E + "v/"))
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
				case 4 -> Json.createObjectBuilder().add("@value", "v" + random.nextInt(2)).add("@type", E + "D" + random.nextInt(2)).build();
				case 5 -> Json.createObjectBuilder().add("@value", "v" + random.nextInt(2)).add("@language", random.nextBoolean() ? "en" : "nl").build();
				case 6 -> Json.createObjectBuilder().add("@id", E + "s" + random.nextInt(5)).build();
				case 7 -> Json.createObjectBuilder().add("@value", Json.createObjectBuilder().add("k", random.nextInt(2))).add("@type", "@json").build();
				case 8, 9 -> node(depth - 1).build();
				case 10 -> Json.createObjectBuilder().add("@list", values(depth - 1)).build();
				case 11 -> Json.createObjectBuilder().add("@set", values(depth - 1)).build();
				default -> values(depth - 1).build();
			};
		}
	}
}
