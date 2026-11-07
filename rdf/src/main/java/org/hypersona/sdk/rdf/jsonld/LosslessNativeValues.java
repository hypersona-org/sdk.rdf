package org.hypersona.sdk.rdf.jsonld;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import org.eclipse.rdf4j.model.vocabulary.XSD;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Turns expanded JSON-LD typed values into JSON numbers and booleans when the lexical form is one
 * Titanium reads back from that JSON value.
 *
 * <p>{@code xsd:boolean} converts for {@code true} and {@code false}. {@code xsd:integer} converts
 * when the lexical form is the canonical integer and the value is below 10<sup>21</sup>; at
 * 10<sup>21</sup> a JSON number is read back as {@code xsd:double}. {@code xsd:double} converts when
 * the lexical form is the scientific form Titanium writes for a JSON number and that number is read
 * back as a double. Those three come back as the same literal.
 *
 * <p>{@code xsd:int}, {@code xsd:long} and {@code xsd:float} use the same lexical rule, because
 * Titanium 1.7 converts them and generated schemas expect a JSON number. Reading the number back
 * yields {@code xsd:integer} or {@code xsd:double}.
 */
final class LosslessNativeValues {

    private static final String VALUE = "@value";
    private static final String TYPE = "@type";
    private static final BigDecimal READS_AS_DOUBLE_FROM = BigDecimal.ONE.movePointRight(21);
    private static final Pattern INTEGER = Pattern.compile("-?[0-9]+");
    private static final Pattern DECIMAL_OR_EXPONENT = Pattern.compile(
            "[+-]?(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?");
    private static final Set<String> INTEGERS = Set.of(
            XSD.INTEGER.stringValue(), XSD.INT.stringValue(), XSD.LONG.stringValue());
    private static final Set<String> DOUBLES = Set.of(XSD.DOUBLE.stringValue(), XSD.FLOAT.stringValue());

    private LosslessNativeValues() {
    }

    static JsonArray apply(JsonArray expanded) {
        return (JsonArray) convert(expanded);
    }

    /**
     * Whether native types emit this literal as a JSON number or boolean.
     * {@code datatypeIri} is the full datatype IRI.
     */
    static boolean emits(String datatypeIri, String lexical) {
        if (datatypeIri == null || lexical == null) {
            return false;
        }
        if (XSD.BOOLEAN.stringValue().equals(datatypeIri)) {
            return "true".equals(lexical) || "false".equals(lexical);
        }
        if (INTEGERS.contains(datatypeIri)) {
            return canonicalInteger(lexical).isPresent();
        }
        if (DOUBLES.contains(datatypeIri)) {
            return canonicalDouble(lexical);
        }
        return false;
    }

    private static JsonValue convert(JsonValue value) {
        if (value instanceof JsonArray array) {
            JsonArrayBuilder converted = Json.createArrayBuilder();
            array.forEach(item -> converted.add(convert(item)));
            return converted.build();
        }
        if (value instanceof JsonObject object) {
            Optional<JsonValue> nativeValue = object.size() == 2 && object.get(VALUE) instanceof JsonString lexical
                    && object.get(TYPE) instanceof JsonString type
                    ? nativeValue(lexical.getString(), type.getString())
                    : Optional.empty();
            if (nativeValue.isPresent()) {
                return Json.createObjectBuilder().add(VALUE, nativeValue.get()).build();
            }
            JsonObjectBuilder converted = Json.createObjectBuilder();
            object.forEach((key, member) -> converted.add(key, VALUE.equals(key) ? member : convert(member)));
            return converted.build();
        }
        return value;
    }

    private static Optional<JsonValue> nativeValue(String lexical, String datatype) {
        if (!emits(datatype, lexical)) {
            return Optional.empty();
        }
        if (XSD.BOOLEAN.stringValue().equals(datatype)) {
            return Optional.of("true".equals(lexical) ? JsonValue.TRUE : JsonValue.FALSE);
        }
        if (INTEGERS.contains(datatype)) {
            return Optional.of(Json.createValue(new BigInteger(lexical)));
        }
        return Optional.of(Json.createValue(new BigDecimal(lexical)));
    }

    private static Optional<BigInteger> canonicalInteger(String lexical) {
        if (!INTEGER.matcher(lexical).matches()) {
            return Optional.empty();
        }
        BigInteger integer = new BigInteger(lexical);
        boolean readsBackUnchanged = integer.toString().equals(lexical)
                && integer.compareTo(READS_AS_DOUBLE_FROM.toBigInteger()) < 0;
        return readsBackUnchanged ? Optional.of(integer) : Optional.empty();
    }

    private static boolean canonicalDouble(String lexical) {
        if (!DECIMAL_OR_EXPONENT.matcher(lexical).matches()) {
            return false;
        }
        BigDecimal decimal;
        try {
            decimal = new BigDecimal(lexical);
        } catch (NumberFormatException e) {
            return false;
        }
        JsonNumber number;
        try {
            number = Json.createValue(decimal);
        } catch (NumberFormatException e) {
            return false;
        }
        boolean fractional = !number.isIntegral() && number.doubleValue() % -1 != 0;
        boolean readsAsDouble = fractional || decimal.compareTo(READS_AS_DOUBLE_FROM) >= 0;
        return readsAsDouble && lexical.equals(titaniumLexical(decimal));
    }

    private static String titaniumLexical(BigDecimal decimal) {
        var symbols = DecimalFormatSymbols.getInstance(Locale.ENGLISH);
        DecimalFormat format = new DecimalFormat("0.0##############E0", symbols);
        format.setMinimumFractionDigits(1);
        return format.format(decimal);
    }
}
