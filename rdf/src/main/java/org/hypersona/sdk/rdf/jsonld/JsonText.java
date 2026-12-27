package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jcs.Jcs;
import jakarta.json.JsonArray;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * The text of a JSON literal ({@code rdf:JSON}). It is that of the JSON Canonicalization Scheme (RFC 8785) but for two
 * numbers: one with more digits than 64 bits hold keeps them all, where the RFC rounds it, and one from 0.0000001 up to
 * 0.000001 is written out, where the RFC has {@code 1e-7}.
 *
 * <p>titanium-jcs 1.1.1 writes the texts. It cannot write the numbers: it keeps one digit of a negative number and of a
 * very large one, and one or none of a very small one, so {@code -3.75} becomes {@code -4e00}. A positive number that it
 * does write right has the same text here, since documents people stored were read with it ({@code JsonTextTest}).
 */
final class JsonText {

    /** The exponents of the numbers that are written out: from this one, and up to but not with {@link #LARGE}. */
    private static final int SMALLEST = -7;
    private static final int LARGE = 21;

    private JsonText() {
    }

    /** Goes through {@code value} with a list of what is still to write, so a deep value is no more work than a flat one. */
    static String of(JsonValue value) {
        StringBuilder text = new StringBuilder();
        Deque<Object> open = new ArrayDeque<>();
        open.push(value);
        while (!open.isEmpty()) {
            switch (open.pop()) {
                case String written -> text.append(written);
                case JsonArray array -> openArray(array, open);
                case JsonObject object -> openObject(object, open);
                case JsonNumber number -> writeNumber(number.bigDecimalValue(), text);
                case Object other -> text.append(Jcs.canonize((JsonValue) other));
            }
        }
        return text.toString();
    }

    private static void openArray(JsonArray array, Deque<Object> open) {
        open.push("]");
        for (int i = array.size() - 1; i >= 0; i--) {
            open.push(array.get(i));
            if (i > 0) {
                open.push(",");
            }
        }
        open.push("[");
    }

    private static void openObject(JsonObject object, Deque<Object> open) {
        open.push("}");
        List<String> names = object.keySet().stream().sorted().toList();
        for (int i = names.size() - 1; i >= 0; i--) {
            open.push(object.get(names.get(i)));
            open.push((i > 0 ? ",\"" : "\"") + Jcs.escape(names.get(i)) + "\":");
        }
        open.push("{");
    }

    /** Written out from 0.0000001 up to 1e21, and with an exponent outside that. */
    private static void writeNumber(BigDecimal value, StringBuilder text) {
        if (value.signum() < 0) {
            text.append('-');
        }
        BigDecimal stripped = value.abs().stripTrailingZeros();
        String digits = stripped.unscaledValue().toString();
        long exponent = digits.length() - 1L - stripped.scale();
        if (exponent >= SMALLEST && exponent < LARGE) {
            text.append(stripped.toPlainString());
            return;
        }
        text.append(digits.charAt(0));
        if (digits.length() > 1) {
            text.append('.').append(digits, 1, digits.length());
        }
        text.append(exponent < 0 ? "e" : "e+").append(exponent);
    }
}
