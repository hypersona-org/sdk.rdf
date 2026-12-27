package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jcs.Jcs;
import jakarta.json.JsonArray;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;

import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The text of a JSON literal ({@code rdf:JSON}): the JSON Canonicalization Scheme (RFC 8785), but a number never loses
 * a digit, where the RFC rounds it to 64 bits.
 *
 * <p>titanium-jcs 1.1.1 writes the texts. It cannot write the numbers: it keeps one digit of a negative number and of a
 * very large one, and one or none of a very small one, so {@code -3.75} becomes {@code -4e00}. A number that it does write right has the same
 * text here, since documents people stored were read with it ({@code JsonTextTest}).
 */
final class JsonText {

    /** The exponents of the numbers that are written out: from this one, and up to but not with {@link #LARGE}. */
    private static final int SMALLEST = -7;
    private static final int LARGE = 21;

    private JsonText() {
    }

    static String of(JsonValue value) {
        return switch (value) {
            case JsonArray array -> array.stream().map(JsonText::of).collect(Collectors.joining(",", "[", "]"));
            case JsonObject object -> object.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(member -> "\"" + Jcs.escape(member.getKey()) + "\":" + of(member.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
            case JsonNumber number -> number(number.bigDecimalValue());
            default -> Jcs.canonize(value);
        };
    }

    /** Written out between 0.0000001 and 1e21, and with an exponent outside that. */
    private static String number(BigDecimal value) {
        if (value.signum() < 0) {
            return "-" + number(value.negate());
        }
        BigDecimal stripped = value.stripTrailingZeros();
        String digits = stripped.unscaledValue().toString();
        long exponent = digits.length() - 1L - stripped.scale();
        if (exponent >= SMALLEST && exponent < LARGE) {
            return stripped.toPlainString();
        }
        return digits.charAt(0) + (digits.length() > 1 ? "." + digits.substring(1) : "") + "e"
                + (exponent < 0 ? "" : "+") + exponent;
    }
}
