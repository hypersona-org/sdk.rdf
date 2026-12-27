package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.eclipse.rdf4j.model.Statement;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import com.apicatalog.jsonld.Document;
import com.apicatalog.jsonld.JsonLdException;
import com.apicatalog.jsonld.JsonLd.Version;
import com.apicatalog.jsonld.Options;
import com.apicatalog.jsonld.loader.DocumentLoader;
import com.apicatalog.jsonld.loader.LoaderException;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

/** Holds the SDK against Titanium JSON-LD 1.7.0 on every input of the W3C JSON-LD API test suite. */
@EnabledIfEnvironmentVariable(named = "JSONLD_API_TESTS", matches = ".+")
class W3cToRdfEquivalenceTest {

	private static final String BASE = "https://w3c.github.io/json-ld-api/tests/";
	private static final Path TESTS = Path.of(Optional.ofNullable(System.getenv("JSONLD_API_TESTS")).orElse("."));

	/** Every document of the suite, by address. */
	private static final Map<String, String> DOCUMENTS = documents();

	private static final DocumentLoader LOADER = (url, options) -> document(url.toString());

	@TestFactory
	Stream<DynamicTest> toRdfMatchesTitanium17OnEveryTestInput() {
		return Stream.of("toRdf", "expand", "flatten", "compact")
				.flatMap(W3cToRdfEquivalenceTest::entries)
				.filter(entry -> entry.getString("input", "").endsWith(".jsonld"))
				.map(entry -> DynamicTest.dynamicTest(entry.getString("@id") + " " + entry.getString("input"), () -> {
					var input = BASE + entry.getString("input");
					var options = options(entry.getJsonObject("option"));
					var reference = new HashMap<>(options);
					reference.put("documentUrl", input);
					assertThat(run(input, options))
							.isEqualTo(Titanium17Reference.toRdf(DOCUMENTS.get(input), DOCUMENTS, reference));
				}));
	}

	private static Stream<JsonObject> entries(String manifest) {
		try (var reader = Json.createReader(new StringReader(DOCUMENTS.get(BASE + manifest + "-manifest.jsonld")))) {
			return reader.readObject().getJsonArray("sequence").stream()
					.map(JsonValue::asJsonObject)
					.map(test -> Json.createObjectBuilder(test).add("@id", manifest + test.getString("@id")).build());
		}
	}

	private static Object run(String input, Map<String, String> settings) {
		var options = JsonLdToRdfConverter.options(LOADER);
		settings.forEach((name, value) -> {
			switch (name) {
				case "base" -> options.base(value);
				case "expandContext" -> options.expandContext(value);
				case "processingMode" -> options.mode(value.endsWith("1.0") ? Version.V1_0 : Version.V1_1);
				default -> throw new IllegalArgumentException(name);
			}
		});
		var statements = new ArrayList<Statement>();
		try {
			JsonLdToRdfConverter.toStatements(document(input), options, statements::add);
			return statements.stream().map(Titanium17Reference::quad).toList();
		} catch (JsonLdException e) {
			return e.code().name();
		} catch (LoaderException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Document document(String url) throws LoaderException {
		var json = DOCUMENTS.get(url);
		if (json == null) {
			throw new LoaderException(LoaderException.ErrorCode.NOT_FOUND, URI.create(url));
		}
		var document = JsonLdDocuments.read(new StringReader(json));
		return new Document(URI.create(url), document.content(), document.contentType(), null, null);
	}

	private static Map<String, String> options(JsonObject option) {
		var options = new HashMap<String, String>();
		if (option != null) {
			for (var name : new String[] {"base", "expandContext", "processingMode"}) {
				if (option.get(name) instanceof JsonString value) {
					options.put(name, (name.equals("expandContext") ? BASE : "") + value.getString());
				}
			}
		}
		return options;
	}

	private static Map<String, String> documents() {
		try (var files = Files.walk(TESTS)) {
			return files.filter(file -> file.toString().endsWith(".jsonld")).collect(Collectors.toMap(
					file -> BASE + TESTS.relativize(file).toString().replace('\\', '/'),
					W3cToRdfEquivalenceTest::read));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
