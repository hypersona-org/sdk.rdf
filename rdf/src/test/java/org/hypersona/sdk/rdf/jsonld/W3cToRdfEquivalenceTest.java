package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdErrorCode;
import com.apicatalog.jsonld.JsonLdOptions;
import com.apicatalog.jsonld.JsonLdOptions.RdfDirection;
import com.apicatalog.jsonld.JsonLdVersion;
import com.apicatalog.jsonld.document.Document;
import com.apicatalog.jsonld.document.JsonDocument;
import com.apicatalog.jsonld.http.media.MediaType;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.processor.ToRdfProcessor;
import com.apicatalog.rdf.api.RdfQuadConsumer;

import jakarta.json.JsonObject;
import jakarta.json.JsonValue;

@EnabledIfEnvironmentVariable(named = "JSONLD_API_TESTS", matches = ".+")
class W3cToRdfEquivalenceTest {

	private static final String BASE = "https://w3c.github.io/json-ld-api/tests/";
	private static final Path TESTS = Path.of(Optional.ofNullable(System.getenv("JSONLD_API_TESTS")).orElse("."));

	private static final DocumentLoader LOADER = (url, options) -> {
		var path = url.toString().startsWith(BASE) ? TESTS.resolve(url.toString().substring(BASE.length())) : null;
		if (path == null || !Files.isRegularFile(path)) {
			throw new JsonLdError(JsonLdErrorCode.LOADING_DOCUMENT_FAILED, url.toString());
		}
		try (InputStream in = Files.newInputStream(path)) {
			var document = JsonDocument.of(MediaType.JSON_LD, in);
			document.setDocumentUrl(url);
			return document;
		}
		catch (IOException e) {
			throw new JsonLdError(JsonLdErrorCode.LOADING_DOCUMENT_FAILED, e);
		}
	};

	@TestFactory
	Stream<DynamicTest> toRdfMatchesTitaniumOnEveryTestInput() {
		return Stream.of("toRdf", "expand", "flatten", "compact")
				.flatMap(W3cToRdfEquivalenceTest::entries)
				.filter(entry -> entry.getString("input", "").endsWith(".jsonld"))
				.map(entry -> DynamicTest.dynamicTest(entry.getString("@id") + " " + entry.getString("input"), () -> {
					var input = URI.create(BASE + entry.getString("input"));
					assertThat(run(true, input, entry)).isEqualTo(run(false, input, entry));
				}));
	}

	private static Stream<JsonObject> entries(String manifest) {
		try (InputStream in = Files.newInputStream(TESTS.resolve(manifest + "-manifest.jsonld"))) {
			var tests = JsonDocument.of(in).getJsonContent().orElseThrow().asJsonObject().getJsonArray("sequence");
			return tests.stream().map(JsonValue::asJsonObject).map(test -> withId(manifest, test)).toList().stream();
		}
		catch (IOException | JsonLdError e) {
			throw new IllegalStateException(e);
		}
	}

	private static JsonObject withId(String manifest, JsonObject test) {
		return jakarta.json.Json.createObjectBuilder(test).add("@id", manifest + test.getString("@id")).build();
	}

	private static Object run(boolean sdk, URI input, JsonObject entry) {
		var quads = new ArrayList<List<String>>();
		RdfQuadConsumer consumer = (s, p, o, datatype, language, direction, graph) -> {
			quads.add(Arrays.asList(s, p, o, datatype, language, direction, graph));
			return null;
		};
		try {
			var options = options(entry.getJsonObject("option"));
			Document document = LOADER.loadDocument(input, null);
			if (sdk) {
				JsonLdToRdfConverter.toRdf(consumer, document, options);
			} else {
				ToRdfProcessor.toRdf(consumer, document, options);
			}
			return quads;
		}
		catch (JsonLdError e) {
			return e.getCode();
		}
	}

	private static JsonLdOptions options(JsonObject option) {
		var options = new JsonLdOptions(LOADER);
		if (option == null) {
			return options;
		}
		if (option.containsKey("base")) {
			options.setBase(URI.create(option.getString("base")));
		}
		if (option.containsKey("expandContext")) {
			options.setExpandContext(BASE + option.getString("expandContext"));
		}
		if (option.containsKey("processingMode")) {
			options.setProcessingMode(JsonLdVersion.of(option.getString("processingMode")));
		}
		if (option.containsKey("produceGeneralizedRdf")) {
			options.setProduceGeneralizedRdf(option.getBoolean("produceGeneralizedRdf"));
		}
		if (option.containsKey("rdfDirection")) {
			options.setRdfDirection(RdfDirection.valueOf(option.getString("rdfDirection").toUpperCase().replace('-', '_')));
		}
		return options;
	}
}
