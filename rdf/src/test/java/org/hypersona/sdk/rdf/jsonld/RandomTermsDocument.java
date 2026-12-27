package org.hypersona.sdk.rdf.jsonld;

import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonValue;
import jakarta.json.spi.JsonProvider;

import java.io.StringReader;
import java.util.List;
import java.util.Random;

/**
 * A document that uses what a context can do, the same one for the same seed: other names for keywords, every kind of
 * container, terms with a type, a language or a context of their own, and values that stand in a place they do not fit.
 * About half of them cannot be read.
 *
 * <p>It leaves out what Titanium 2 is known to read in another way than 1.7, which {@link JsonLdToRdfEquivalenceTest}
 * lists. So a document has either maps, or contexts that end with the node they are for: the one of the type {@code T}
 * and the one with {@code @propagate}.
 */
record RandomTermsDocument(Random random, boolean withMaps) {

	private static final JsonProvider JSON = JsonProvider.provider();

	private static final JsonObject CONTEXT = object("""
			{"@vocab": "https://e/", "type": "@type", "id": "@id", "nest": "@nest", "included": "@included",
			 "value": "@value", "language": "@language", "set": "@set", "list": "@list", "graph": "@graph",
			 "prefix": "https://e/prefix/",
			 "reverse": {"@reverse": "https://e/q"},
			 "byIndex": {"@container": "@index"},
			 "byProperty": {"@container": "@index", "@index": "property"},
			 "byType": {"@container": "@type"},
			 "byId": {"@container": "@id"},
			 "byLanguage": {"@container": "@language"},
			 "inGraph": {"@container": "@graph"},
			 "graphById": {"@container": ["@graph", "@id"]},
			 "graphByIndex": {"@container": ["@graph", "@index"]},
			 "other": {"@id": "same"},
			 "link": {"@id": "https://e/same", "@type": "@id"},
			 "word": {"@type": "@vocab"},
			 "json": {"@type": "@json"},
			 "typed": {"@type": "https://e/D"},
			 "dutch": {"@language": "nl-BE"},
			 "plain": {"@type": "@none"},
			 "listed": {"@id": "same", "@container": "@list"},
			 "asSet": {"@id": "same", "@container": "@set"},
			 "scoped": {"@context": {"same": "https://e/elsewhere"}},
			 "T": {"@id": "https://e/T", "@context": {"same": "https://e/typed", "byIndex": "https://e/plainIndex"}}}""");

	private static final List<JsonObject> INNER_CONTEXTS = List.of(object("{}"), object("{\"@vocab\": null}"),
			object("{\"@base\": \"https://other/\"}"), object("{\"@language\": \"fr\"}"));
	private static final JsonObject ENDS_WITH_THE_NODE =
			object("{\"@propagate\": false, \"same\": \"https://e/here\"}");

	private static final List<String> NODES = List.of("nest", "@nest", "included", "@included", "graph", "@graph");
	private static final List<String> MAPS = List.of("byIndex", "byProperty", "byType", "byId", "graphById", "graphByIndex");
	private static final List<String> PROPERTIES = List.of("reverse", "inGraph", "other", "link", "word", "json", "typed",
			"dutch", "plain", "listed", "asSet", "scoped", "same", "x", "https://e/same", "prefix:a", "_:p",
			"@foo", "", "rel/x", "@1", "x y");
	private static final List<String> STRINGS = List.of("A", "B", "@type", "@id", "@none", "@1", "https://e/a", "#f",
			"", "_:b1", "_:b 2", "prefix:a", "en", "nl-BE", "NL", "a b", "../q", "//h/p", "?q", "urn:x", "e:", "\u00e9",
			"\u0000", "1", "true");
	private static final List<String> SCALARS = List.of("1", "1.0", "1.5", "-0", "0.1", "1e21", "1e-7", "1E400",
			"123456789012345678901", "true", "false");

	RandomTermsDocument(Random random) {
		this(random, random.nextBoolean());
	}

	/** A document Titanium 1.7 could read. */
	String readable() {
		var document = document();
		while (!isReadable(document)) {
			document = document();
		}
		return document;
	}

	private static boolean isReadable(String document) {
		try {
			return Titanium17Reference.toRdf(document) instanceof List;
		} catch (IllegalStateException | NullPointerException e) {
			// The answer of 1.7 to some malformed documents.
			return false;
		}
	}

	private String document() {
		var document = node(3);
		return JSON.createObjectBuilder(document).add("@context", CONTEXT).build().toString();
	}

	private JsonObject node(int depth) {
		var node = JSON.createObjectBuilder();
		if (random.nextInt(25) == 0) {
			node.add("@context", withMaps || random.nextInt(5) > 0 ? oneOf(INNER_CONTEXTS) : ENDS_WITH_THE_NODE);
		}
		if (random.nextInt(4) == 0) {
			node.add(random.nextBoolean() ? "@id" : "id", string());
		}
		if (random.nextInt(4) == 0) {
			node.add(random.nextBoolean() ? "@type" : "type",
					random.nextBoolean() ? string() : JSON.createArrayBuilder().add(string()).add(string()).build());
		}
		if (random.nextInt(20) == 0) {
			node.add("@index", string());
		}
		for (int i = 1 + random.nextInt(3); i > 0; i--) {
			addProperty(node, depth);
		}
		return node.build();
	}

	private void addProperty(JsonObjectBuilder node, int depth) {
		switch (withMaps ? random.nextInt(10) : 2 + random.nextInt(8)) {
			case 0, 1 -> node.add(oneOf(MAPS), random.nextInt(5) == 0 ? value(depth) : map(depth));
			case 2 -> node.add(oneOf(NODES), depth == 0 ? JsonValue.EMPTY_JSON_OBJECT : nodes(depth - 1));
			case 3 -> node.add("byLanguage", languages());
			case 4 -> node.add("@reverse", JSON.createObjectBuilder().add("q", value(depth)));
			default -> node.add(oneOf(PROPERTIES), value(depth));
		}
	}

	private JsonValue nodes(int depth) {
		return random.nextInt(3) == 0
				? JSON.createArrayBuilder().add(node(depth)).add(node(depth)).build()
				: node(depth);
	}

	private JsonValue map(int depth) {
		var map = JSON.createObjectBuilder();
		for (int i = random.nextInt(4); i > 0; i--) {
			map.add(oneOf(STRINGS), value(Math.max(depth - 1, 0)));
		}
		return map.build();
	}

	private JsonValue languages() {
		var map = JSON.createObjectBuilder();
		for (int i = random.nextInt(4); i > 0; i--) {
			map.add(oneOf(STRINGS), random.nextBoolean()
					? string() : JSON.createArrayBuilder().add(string()).add(string()).build());
		}
		return map.build();
	}

	private JsonValue value(int depth) {
		return random.nextInt(8) == 0 ? JsonValue.NULL : something(depth);
	}

	/** A value that is not {@code null}, for a set or a list. */
	private JsonValue something(int depth) {
		return switch (random.nextInt(depth > 0 ? 15 : 6)) {
			case 0, 1, 2, 3 -> string();
			case 4, 5 -> scalar();
			case 6, 7 -> array(depth);
			case 8, 9 -> valueObject();
			case 10 -> JSON.createObjectBuilder().add(random.nextBoolean() ? "@set" : "set", something(depth - 1)).build();
			case 11 -> JSON.createObjectBuilder().add(random.nextBoolean() ? "@list" : "list", something(depth - 1)).build();
			default -> node(depth - 1);
		};
	}

	private JsonValue array(int depth) {
		JsonArrayBuilder array = JSON.createArrayBuilder();
		for (int i = random.nextInt(4); i > 0; i--) {
			array.add(value(depth - 1));
		}
		return array.build();
	}

	private JsonValue valueObject() {
		var object = JSON.createObjectBuilder().add(random.nextBoolean() ? "@value" : "value", something(0));
		if (random.nextBoolean()) {
			object.add(random.nextBoolean() ? "@type" : "type", string());
		}
		if (random.nextInt(3) == 0) {
			object.add(random.nextBoolean() ? "@language" : "language", string());
		}
		if (random.nextInt(6) == 0) {
			object.add("@index", string());
		}
		if (random.nextInt(8) == 0) {
			object.add("@direction", "rtl");
		}
		return object.build();
	}

	private JsonValue string() {
		return JSON.createValue(!withMaps && random.nextInt(STRINGS.size()) == 0 ? "T" : oneOf(STRINGS));
	}

	private JsonValue scalar() {
		try (var reader = JSON.createReader(new StringReader(oneOf(SCALARS)))) {
			return reader.readValue();
		}
	}

	private <T> T oneOf(List<T> values) {
		return values.get(random.nextInt(values.size()));
	}

	private static JsonObject object(String json) {
		try (var reader = JSON.createReader(new StringReader(json))) {
			return reader.readObject();
		}
	}
}
