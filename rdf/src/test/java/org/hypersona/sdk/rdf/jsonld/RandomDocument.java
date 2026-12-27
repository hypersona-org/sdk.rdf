package org.hypersona.sdk.rdf.jsonld;

import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonValue;
import jakarta.json.spi.JsonProvider;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Random;

/** A document with a bit of everything that becomes RDF, the same one for the same seed. */
record RandomDocument(Random random) {

	private static final JsonProvider JSON = JsonProvider.provider();
	private static final String E = "https://e/";

	/** A document that can be read: a repeated {@code @index} is the one thing in here that cannot. */
	JsonValue valid() {
		var document = document();
		while (Titanium17Reference.toRdf(document.toString()) instanceof String) {
			document = document();
		}
		return document;
	}

	JsonValue document() {
		var nodes = JSON.createArrayBuilder();
		for (int i = 0, n = 1 + random.nextInt(4); i < n; i++) {
			nodes.add(node(3));
		}
		if (random.nextInt(4) == 0) {
			var context = JSON.createObjectBuilder().add("@vocab", E + "v/");
			if (random.nextBoolean()) {
				context.add("@language", language());
			}
			if (random.nextInt(4) == 0) {
				context.add("@direction", direction());
			}
			return JSON.createObjectBuilder()
					.add("@context", context)
					.add("@graph", nodes)
					.build();
		}
		return nodes.build();
	}

	private JsonObjectBuilder node(int depth) {
		var node = JSON.createObjectBuilder();
		if (random.nextInt(10) < 7) {
			node.add("@id", random.nextBoolean() ? E + "s" + random.nextInt(5) : "_:b" + random.nextInt(4));
		}
		var types = random.nextInt(10);
		if (types < 2) {
			node.add("@type", type());
		} else if (types < 4) {
			node.add("@type", JSON.createArrayBuilder().add(type()).add(type()));
		}
		if (random.nextInt(20) == 0) {
			node.add("@index", "i" + random.nextInt(2));
		}
		for (int p = 0, n = random.nextInt(4); p < n; p++) {
			node.add(random.nextInt(8) == 0 ? "term" + random.nextInt(2) : E + "p" + random.nextInt(4), values(depth));
		}
		if (depth > 0 && random.nextInt(10) == 0) {
			node.add("@reverse", JSON.createObjectBuilder().add(E + "r" + random.nextInt(2), node(depth - 1)));
		}
		if (depth > 0 && random.nextInt(12) == 0) {
			node.add("@graph", JSON.createArrayBuilder().add(node(depth - 1)).add(node(depth - 1)));
		}
		if (depth > 0 && random.nextInt(20) == 0) {
			node.add("@included", JSON.createArrayBuilder().add(node(depth - 1)));
		}
		return node;
	}

	private String type() {
		return random.nextInt(5) == 0 ? "_:t" + random.nextInt(2) : E + "T" + random.nextInt(4);
	}

	private JsonArrayBuilder values(int depth) {
		var values = JSON.createArrayBuilder();
		for (int i = 0, n = random.nextInt(10) == 0 ? 40 : random.nextInt(5); i < n; i++) {
			values.add(value(depth));
		}
		return values;
	}

	private JsonValue value(int depth) {
		return switch (random.nextInt(depth > 0 ? 13 : 8)) {
			case 0 -> number();
			case 1 -> JSON.createValue(random.nextInt(2) + 0.5);
			case 2 -> random.nextBoolean() ? JsonValue.TRUE : JsonValue.FALSE;
			case 3 -> JSON.createValue("v" + random.nextInt(3));
			case 4 -> shuffled(Map.of("@value", JSON.createValue("v" + random.nextInt(2)), "@type", JSON.createValue(E + "D" + random.nextInt(2))));
			case 5 -> languageValue();
			case 6 -> JSON.createObjectBuilder().add("@id", E + "s" + random.nextInt(5)).build();
			case 7 -> shuffled(Map.of("@value", shuffled(Map.of("k", JSON.createValue(random.nextInt(2)), "j", shuffled(Map.of("a", JsonValue.TRUE, "b", JSON.createValue(random.nextInt(2)))))), "@type", JSON.createValue("@json")));
			case 8, 9 -> node(depth - 1).build();
			case 10 -> JSON.createObjectBuilder().add("@list", values(depth - 1)).build();
			case 11 -> JSON.createObjectBuilder().add("@set", values(depth - 1)).build();
			default -> values(depth - 1).build();
		};
	}

	private JsonValue languageValue() {
		if (random.nextBoolean()) {
			return shuffled(Map.of("@value", JSON.createValue("v" + random.nextInt(2)), "@language", JSON.createValue(language())));
		}
		return shuffled(Map.of("@value", JSON.createValue("v" + random.nextInt(2)), "@language", JSON.createValue(language()), "@direction", JSON.createValue(direction())));
	}

	private JsonValue number() {
		return switch (random.nextInt(12)) {
			case 0 -> JSON.createValue(new BigInteger("9223372036854775808"));
			case 1 -> JSON.createValue(new BigInteger("-123456789012345678901234567890"));
			case 2 -> JSON.createValue(new BigDecimal("1E3"));
			case 3 -> JSON.createValue(new BigDecimal("1.0"));
			case 4 -> JSON.createValue(new BigDecimal("0.1234567890123456789"));
			default -> JSON.createValue(random.nextInt(3));
		};
	}

	private String language() {
		return switch (random.nextInt(4)) {
			case 0 -> "nl-BE";
			case 1 -> "nl";
			default -> "en";
		};
	}

	private String direction() {
		return random.nextBoolean() ? "ltr" : "rtl";
	}

	private JsonValue shuffled(Map<String, JsonValue> entries) {
		var keys = new ArrayList<>(entries.keySet());
		Collections.sort(keys);
		Collections.shuffle(keys, random);
		var object = JSON.createObjectBuilder();
		keys.forEach(key -> object.add(key, entries.get(key)));
		return object.build();
	}
}
