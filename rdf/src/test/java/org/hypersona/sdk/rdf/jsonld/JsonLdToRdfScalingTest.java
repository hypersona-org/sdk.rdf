package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;

import org.eclipse.rdf4j.model.Model;
import org.hypersona.sdk.rdf.DocumentLoaderHelper;
import org.hypersona.sdk.rdf.utils.RdfUtils;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.rdf.primitive.flow.QuadAcceptor;
import com.apicatalog.rdf.primitive.set.OrderedQuadDataset;

@EnabledIf("org.hypersona.sdk.rdf.jsonld.PerformanceTest#profilingEnabled")
class JsonLdToRdfScalingTest {

	private static final double MAX_SECONDS = setting("JSONLD_SCALING_MAX_SECONDS", 5);
	private static final double MAX_BYTES = setting("JSONLD_SCALING_MAX_BYTES", 10 * 1024 * 1024);
	private static final String SHAPES = Optional.ofNullable(System.getenv("JSONLD_SCALING_SHAPES")).orElse("");
	private static final boolean TITANIUM = "titanium".equals(System.getenv("JSONLD_SCALING_IMPL"));
	private static final DocumentLoader LOADER = DocumentLoaderHelper.createTestInstance();

	private final JsonLdToRdfConverter converter = new JsonLdToRdfConverter(LOADER);

	enum Shape {
		PLAIN(1_000, n -> "{\"@id\":\"https://e/a\",\"https://e/v\":" + numbers(0, n) + "}"),
		NESTED(1_000, n -> {
			var doc = new StringBuilder("{\"@id\":\"https://e/a\",\"https://e/v\":[");
			for (int i = 0; i < n / 100; i++) {
				doc.append(i == 0 ? "" : ",").append(numbers(i * 100, i * 100 + 100));
			}
			return doc.append("]}").toString();
		}),
		LIST(1_000, n -> "{\"@id\":\"https://e/a\",\"https://e/l\":{\"@list\":" + numbers(0, n) + "}}"),
		NODES(1_000, n -> {
			var doc = new StringBuilder("{\"@graph\":[");
			for (int i = 0; i < n; i++) {
				doc.append(i == 0 ? "" : ",").append("{\"@id\":\"https://e/n").append(i).append("\",\"https://e/v\":").append(i).append('}');
			}
			return doc.append("]}").toString();
		}),
		SAME_ID(4_096, n -> {
			var doc = new StringBuilder("[");
			for (int o = 0; o < n / 4_096; o++) {
				doc.append(o == 0 ? "" : ",").append("{\"@id\":\"https://e/a\",\"https://e/p\":").append(strings(o * 4_096, o * 4_096 + 4_096)).append('}');
			}
			return doc.append(']').toString();
		}),
		SHARED_NODE(1_000, n -> {
			var doc = new StringBuilder("{\"@id\":\"https://e/b\"");
			for (int k = 0; k < n; k++) {
				doc.append(",\"https://e/k").append(k).append("\":{\"@id\":\"https://e/a\",\"https://e/p\":\"v").append(k).append("\"}");
			}
			return doc.append('}').toString();
		}),
		TYPES(1_000, n -> {
			var doc = new StringBuilder("[");
			for (int i = 0; i < n; i++) {
				doc.append(i == 0 ? "" : ",").append("{\"@id\":\"https://e/a\",\"@type\":\"https://e/T").append(i).append("\"}");
			}
			return doc.append(']').toString();
		}),
		COLLIDING_VALUES(1_000, n -> {
			var doc = new StringBuilder("{\"@id\":\"https://e/a\",\"https://e/v\":[");
			for (int i = 0; i < n; i++) {
				doc.append(i == 0 ? "" : ",").append('"').append(sameHashCode(i)).append('"');
			}
			return doc.append("]}").toString();
		}),
		COLLIDING_NODES(1_000, n -> {
			var doc = new StringBuilder("{\"@graph\":[");
			for (int i = 0; i < n; i++) {
				doc.append(i == 0 ? "" : ",").append("{\"@id\":\"https://e/").append(sameHashCode(i)).append("\",\"https://e/v\":1}");
			}
			return doc.append("]}").toString();
		}),
		TYPE_SCOPED(250, n -> {
			var doc = new StringBuilder("{\"@context\":{\"T\":{\"@id\":\"https://e/T\",\"@context\":{");
			for (int t = 0; t < n; t++) {
				doc.append(t == 0 ? "" : ",").append("\"t").append(t).append("\":\"https://e/t").append(t).append('"');
			}
			doc.append("}}},\"@graph\":[");
			for (int i = 0; i < n; i++) {
				doc.append(i == 0 ? "" : ",").append("{\"@id\":\"https://e/x").append(i).append("\",\"@type\":\"T\",\"t1\":").append(i).append('}');
			}
			return doc.append("]}").toString();
		});

		final int start;
		final IntFunction<String> document;

		Shape(int start, IntFunction<String> document) {
			this.start = start;
			this.document = document;
		}
	}

	@ParameterizedTest
	@EnumSource(Shape.class)
	void scales(Shape shape) throws JsonLdError {
		assumeTrue(SHAPES.isEmpty() || List.of(SHAPES.split(",")).contains(shape.name()));
		for (int n = shape.start;; n *= 2) {
			var json = shape.document.apply(n);
			var bytes = json.getBytes(StandardCharsets.UTF_8).length;
			var last = bytes >= MAX_BYTES;
			for (int fit = 0; last && fit < 2; fit++) {
				n = (int) (n * MAX_BYTES / bytes);
				json = shape.document.apply(n);
				bytes = json.getBytes(StandardCharsets.UTF_8).length;
			}
			var started = System.nanoTime();
			var triples = convert(json).size();
			var seconds = (System.nanoTime() - started) / 1e9;
			System.out.printf("SCALING %-8s %-12s n=%-8d %9.1f KiB %9.3f s %9d triples%n", TITANIUM ? "titanium" : "sdk", shape, n, bytes / 1024.0, seconds, triples);
			assertThat(triples).isPositive();
			if (last || seconds > MAX_SECONDS) {
				return;
			}
		}
	}

	private Model convert(String json) throws JsonLdError {
		if (!TITANIUM) {
			return converter.toRdf4jModel(json);
		}
		var dataset = new OrderedQuadDataset();
		JsonLd.toRdf(JsonDocument.of(new StringReader(json))).loader(LOADER).provide(new QuadAcceptor(dataset));
		return RdfUtils.toModel(dataset);
	}

	private static String sameHashCode(int i) {
		var value = new StringBuilder();
		for (int bit = 0; bit < 20; bit++) {
			value.append((i >> bit & 1) == 0 ? "Aa" : "BB");
		}
		return value.toString();
	}

	private static String numbers(int from, int to) {
		var values = new StringBuilder("[");
		for (int i = from; i < to; i++) {
			values.append(i == from ? "" : ",").append(i);
		}
		return values.append(']').toString();
	}

	private static String strings(int from, int to) {
		var values = new StringBuilder("[");
		for (int i = from; i < to; i++) {
			values.append(i == from ? "" : ",").append("\"v").append(i).append('"');
		}
		return values.append(']').toString();
	}

	private static double setting(String name, double fallback) {
		return Optional.ofNullable(System.getenv(name)).map(Double::parseDouble).orElse(fallback);
	}
}
