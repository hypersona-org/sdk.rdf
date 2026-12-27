package org.hypersona.sdk.rdf.jsonld;

import static org.assertj.core.api.Assertions.assertThat;

import com.apicatalog.jcs.Jcs;
import com.sun.management.ThreadMXBean;
import jakarta.json.Json;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;
import java.io.StringReader;
import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Random;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class JsonTextTest {

	private static JsonValue json(String text) {
		try (JsonReader reader = Json.createReader(new StringReader("[" + text + "]"))) {
			return reader.readArray().getFirst();
		}
	}

	@ParameterizedTest
	@CsvSource({"-801631, -801631", "-3.75, -3.75", "-33.8688, -33.8688", "-0.5, -0.5", "-0, 0", "-0.0, 0", "1.50, 1.5",
			"100, 100", "1.5E-9, 1.5e-9", "-15.7E22, -1.57e+23", "1E400, 1e+400", "9007199254740993, 9007199254740993",
			"123456789012345678901234567890, 1.2345678901234567890123456789e+29", "1e20, 100000000000000000000", "1e21, 1e+21",
			"1E-7, 0.0000001", "1.5E-7, 0.00000015", "1E999999999, 1e+999999999", "-1E-999999999, -1e-999999999"})
	void aNumberKeepsAllItsDigits(String number, String text) {
		assertThat(JsonText.of(json(number))).isEqualTo(text);
	}

	@Test
	void aRandomNumberIsTheSameNumberAndHasTheTextOfTitaniumWhereThatIsRight() {
		Random random = new Random(1335);
		int right = 0;
		for (int i = 0; i < 200_000; i++) {
			BigDecimal value = new BigDecimal(new BigInteger(1 + random.nextInt(90), random), random.nextInt(60) - 25);
			value = random.nextBoolean() ? value : value.negate();

			String text = JsonText.of(JsonLdDocuments.JSON.createValue(value));

			assertThat(new BigDecimal(text)).as(text).isEqualByComparingTo(value);
			String titanium = Jcs.canonizeNumber(JsonLdDocuments.JSON.createValue(value));
			if (value.signum() >= 0 && new BigDecimal(titanium).compareTo(value) == 0) {
				right++;
				assertThat(text).isEqualTo(titanium);
			}
		}
		assertThat(right).isGreaterThan(20_000);
	}

	@ParameterizedTest
	@ValueSource(strings = {"null", "true", "[]", "{}", "\"\"", "[[1, 2], [3], [], null]",
			"{\"b\": [1, {\"z\": \"\\u007f\\u0001\\n\\\"\\\\/\", \"a\": 0.5}], \"\\u20ac\": \"\\ud83d\\ude00\", \"\\r\": 1, \"a\": {}}",
			"\"half a pair: \\ud83d\"", "{\"\\ud83d\\ude00\": 1, \"\\ufb33\": 2, \"\\u0080\": 3}"})
	void everythingElseHasTheTextOfTitanium(String text) {
		assertThat(JsonText.of(json(text))).isEqualTo(Jcs.canonize(json(text)));
	}

	@Test
	void aLongTextDeepInAValueIsNotCopiedForEachLevel() {
		JsonValue value = json("[".repeat(250) + "\"" + "a".repeat(2_000_000) + "\"" + "]".repeat(250));
		ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
		long before = threads.getCurrentThreadAllocatedBytes();

		String text = JsonText.of(value);

		assertThat(threads.getCurrentThreadAllocatedBytes() - before).isLessThan(100_000_000);
		assertThat(text).hasSize(2_000_502);
	}

	@Test
	void aValueOfThousandsOfLevelsIsRead() {
		JsonValue value = JsonValue.EMPTY_JSON_ARRAY;
		for (int i = 1; i < 4_000; i++) {
			value = Json.createArrayBuilder().add(value).build();
		}

		assertThat(JsonText.of(value)).isEqualTo("[".repeat(4_000) + "]".repeat(4_000));
	}

	@Test
	void aJsonValueKeepsItsNumbersFromDocumentToModelAndBack() {
		String document = "{\"@id\": \"https://example.com/a\", \"https://example.com/d\": {\"@type\": \"@json\","
				+ " \"@value\": {\"lon\": 151.2093, \"lat\": -33.8688}}}";

		Model model = new JsonLdToRdfConverter(null).toRdf4jModel(document);

		assertThat(model.objects()).singleElement().satisfies(literal -> {
			assertThat(((Literal) literal).getDatatype()).isEqualTo(RDF.JSON);
			assertThat(literal.stringValue()).isEqualTo("{\"lat\":-33.8688,\"lon\":151.2093}");
		});
		assertThat(new RdfToJsonLdConverter(null).expanded(model).toString()).contains("\"lat\":-33.8688");
	}
}
