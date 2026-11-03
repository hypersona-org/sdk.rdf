package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.XSD;

import java.math.BigInteger;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * One row of the literal datatype table that {@link JsonLdContextGenerator}, {@link JsonSchemaGenerator} and
 * {@code ShapeValidator} read, so the context, the schema and the validator agree on every datatype.
 *
 * <p>The rows follow Titanium 1.7: with native types on, framing turns only {@code xsd:boolean},
 * {@code xsd:integer}, {@code xsd:int}, {@code xsd:long}, {@code xsd:double} and {@code xsd:float} literals
 * into JSON natives, and those no longer compact under a coerced term. Every other datatype is coerced and
 * travels as its lexical form in a JSON string. A datatype without a row gets {@link #of}'s fallback: a
 * coerced string accepted only as a literal of that exact datatype.
 *
 * @param iri      the datatype IRI
 * @param json     how JSON carries a value
 * @param minimum  the smallest value a JSON integer may take
 * @param maximum  the largest value a JSON integer may take
 * @param pattern  the pattern a JSON string must match
 * @param format   the JSON Schema format of a JSON string
 * @param accepted the literal datatypes that satisfy a property of this datatype
 */
public record LiteralDatatype(IRI iri, JsonForm json, Optional<BigInteger> minimum, Optional<BigInteger> maximum,
                              Optional<String> pattern, Optional<String> format, Set<IRI> accepted) {

    /** How a value travels in JSON, both when a client writes it and when a stored literal is framed. */
    public enum JsonForm {
        /** A JSON string, with no coercion. */
        TEXT(false),
        /** A {@code {"@value", "@language"}} object, with no coercion. */
        TAGGED_TEXT(false),
        /** A JSON boolean, with no coercion. */
        BOOLEAN(false),
        /** A JSON integer, with no coercion. JSON parses to {@code xsd:integer}. */
        INTEGER(false),
        /** A JSON number, with no coercion. JSON parses to {@code xsd:double}, or {@code xsd:integer} without a fraction. */
        NUMBER(false),
        /** The lexical form in a JSON string, coerced to the datatype. */
        LEXICAL(true),
        /** A JSON integer or the lexical form in a JSON string when written, coerced, and the lexical form when framed. */
        LEXICAL_INTEGER(true);

        private final boolean coerced;

        JsonForm(boolean coerced) {
            this.coerced = coerced;
        }
    }

    private static final Set<IRI> NATIVE_INTEGERS = Set.of(XSD.INTEGER, XSD.LONG, XSD.INT);
    private static final Set<IRI> NATIVE_NUMBERS = Set.of(XSD.DOUBLE, XSD.FLOAT, XSD.INTEGER, XSD.LONG, XSD.INT);

    private static final String SIGNED = "^[+-]?[0-9]+$";
    private static final String UNSIGNED = "^\\+?[0-9]+$";

    private static final Map<IRI, LiteralDatatype> TABLE = table(
            new LiteralDatatype(XSD.STRING, JsonForm.TEXT, Optional.empty(), Optional.empty(),
                    Optional.empty(), Optional.empty(), Set.of(XSD.STRING)),
            new LiteralDatatype(RDF.LANGSTRING, JsonForm.TAGGED_TEXT, Optional.empty(), Optional.empty(),
                    Optional.empty(), Optional.empty(), Set.of(RDF.LANGSTRING)),
            new LiteralDatatype(XSD.BOOLEAN, JsonForm.BOOLEAN, Optional.empty(), Optional.empty(),
                    Optional.empty(), Optional.empty(), Set.of(XSD.BOOLEAN)),
            nativeInteger(XSD.INTEGER, Long.MIN_VALUE, Long.MAX_VALUE),
            nativeInteger(XSD.LONG, Long.MIN_VALUE, Long.MAX_VALUE),
            nativeInteger(XSD.INT, Integer.MIN_VALUE, Integer.MAX_VALUE),
            number(XSD.DOUBLE),
            number(XSD.FLOAT),
            lexical(XSD.DECIMAL, "^[+-]?([0-9]+(\\.[0-9]*)?|\\.[0-9]+)$", null),
            lexicalInteger(XSD.NON_NEGATIVE_INTEGER, BigInteger.ZERO, null, UNSIGNED),
            lexicalInteger(XSD.POSITIVE_INTEGER, BigInteger.ONE, null, "^\\+?0*[1-9][0-9]*$"),
            lexicalInteger(XSD.NON_POSITIVE_INTEGER, null, BigInteger.ZERO, "^(-[0-9]+|\\+?0+)$"),
            lexicalInteger(XSD.NEGATIVE_INTEGER, null, BigInteger.ONE.negate(), "^-0*[1-9][0-9]*$"),
            lexicalInteger(XSD.UNSIGNED_LONG, BigInteger.ZERO, BigInteger.TWO.pow(64).subtract(BigInteger.ONE), UNSIGNED),
            lexicalInteger(XSD.UNSIGNED_INT, BigInteger.ZERO, BigInteger.valueOf(4_294_967_295L), UNSIGNED),
            lexicalInteger(XSD.UNSIGNED_SHORT, BigInteger.ZERO, BigInteger.valueOf(65_535), UNSIGNED),
            lexicalInteger(XSD.UNSIGNED_BYTE, BigInteger.ZERO, BigInteger.valueOf(255), UNSIGNED),
            lexicalInteger(XSD.SHORT, BigInteger.valueOf(Short.MIN_VALUE), BigInteger.valueOf(Short.MAX_VALUE), SIGNED),
            lexicalInteger(XSD.BYTE, BigInteger.valueOf(Byte.MIN_VALUE), BigInteger.valueOf(Byte.MAX_VALUE), SIGNED),
            lexical(XSD.DATETIME, null, "date-time"));

    /** Returns the row for {@code iri}, or a coerced string accepted only as a literal of exactly {@code iri}. */
    public static LiteralDatatype of(IRI iri) {
        var row = TABLE.get(iri);
        return row != null ? row : lexical(iri, null, null);
    }

    /** Returns every row of the table, in a stable order. */
    public static Collection<LiteralDatatype> table() {
        return TABLE.values();
    }

    /** Whether the generated context coerces a property of this datatype with {@code "@type"}. */
    public boolean coerced() {
        return json.coerced;
    }

    /** Whether a stored literal of {@code literalDatatype} satisfies a property of this datatype. */
    public boolean accepts(IRI literalDatatype) {
        return accepted.contains(literalDatatype);
    }

    private static LiteralDatatype nativeInteger(IRI iri, long minimum, long maximum) {
        return new LiteralDatatype(iri, JsonForm.INTEGER, Optional.of(BigInteger.valueOf(minimum)),
                Optional.of(BigInteger.valueOf(maximum)), Optional.empty(), Optional.empty(), NATIVE_INTEGERS);
    }

    private static LiteralDatatype number(IRI iri) {
        return new LiteralDatatype(iri, JsonForm.NUMBER, Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), NATIVE_NUMBERS);
    }

    private static LiteralDatatype lexical(IRI iri, String pattern, String format) {
        return new LiteralDatatype(iri, JsonForm.LEXICAL, Optional.empty(), Optional.empty(),
                Optional.ofNullable(pattern), Optional.ofNullable(format), Set.of(iri));
    }

    private static LiteralDatatype lexicalInteger(IRI iri, BigInteger minimum, BigInteger maximum, String pattern) {
        return new LiteralDatatype(iri, JsonForm.LEXICAL_INTEGER, Optional.ofNullable(minimum),
                Optional.ofNullable(maximum), Optional.of(pattern), Optional.empty(), Set.of(iri));
    }

    private static Map<IRI, LiteralDatatype> table(LiteralDatatype... rows) {
        var table = new LinkedHashMap<IRI, LiteralDatatype>();
        for (var row : rows) {
            table.put(row.iri(), row);
        }
        return Collections.unmodifiableMap(table);
    }
}
