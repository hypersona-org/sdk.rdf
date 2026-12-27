package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.Document;
import com.apicatalog.jsonld.lang.Keywords;
import com.apicatalog.web.media.MediaType;
import jakarta.json.JsonArray;
import jakarta.json.JsonException;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonStructure;
import jakarta.json.JsonValue;
import jakarta.json.spi.JsonProvider;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;

import java.io.InputStream;
import java.io.Reader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns JSON into the documents Titanium JSON-LD 2 reads, and what Titanium answers back into JSON. Titanium 2 has no
 * JSON types of its own: it reads and writes {@link Map}, {@link Collection}, {@link String}, {@link Number},
 * {@link Boolean} and {@code null}.
 */
public final class JsonLdDocuments {

    /** Kept, as {@code jakarta.json.Json} looks the provider up on every call. */
    static final JsonProvider JSON = JsonProvider.provider();

    private JsonLdDocuments() {}

    /** The JSON-LD document {@code json} holds, without an address of its own. */
    public static Document of(JsonStructure json) {
        return document(toNative(json));
    }

    static Document document(Object content) {
        return new Document(null, content, MediaType.JSON_LD, null, null);
    }

    /**
     * Reads a JSON-LD document. The caller closes the stream.
     *
     * @throws JsonLdException when it is not JSON, or neither an object nor an array
     */
    public static Document read(InputStream input) {
        try {
            return of(structure(JSON.createReader(input)));
        } catch (JsonException e) {
            throw notReadable(e);
        }
    }

    /**
     * Reads a JSON-LD document. The caller closes the reader.
     *
     * @throws JsonLdException when it is not JSON, or neither an object nor an array
     */
    public static Document read(Reader input) {
        try {
            return of(structure(JSON.createReader(input)));
        } catch (JsonException e) {
            throw notReadable(e);
        }
    }

    private static JsonStructure structure(JsonReader reader) {
        try (reader) {
            if (reader.readValue() instanceof JsonStructure structure) {
                return structure;
            }
            throw new JsonLdException("Unable to parse Json-LD: neither an object nor an array");
        }
    }

    private static JsonLdException notReadable(JsonException cause) {
        return new JsonLdException("Unable to parse Json-LD", cause);
    }

    /**
     * {@code json} as Titanium reads it. A number is a {@link BigDecimal}, so none loses a digit, and two are equal
     * exactly when the JSON numbers are.
     */
    public static Object toNative(JsonValue json) {
        return switch (json) {
            case JsonObject object -> {
                Map<String, Object> members = LinkedHashMap.newLinkedHashMap(object.size());
                object.forEach((key, value) -> members.put(key, toNative(value)));
                yield members;
            }
            case JsonArray array -> {
                List<Object> items = new ArrayList<>(array.size());
                array.forEach(item -> items.add(toNative(item)));
                yield items;
            }
            case JsonString string -> string.getString();
            case JsonNumber number -> number.bigDecimalValue();
            default -> switch (json.getValueType()) {
                case TRUE -> Boolean.TRUE;
                case FALSE -> Boolean.FALSE;
                default -> null;
            };
        };
    }

    /**
     * A compacted or framed document with its {@code @context} after its properties, where Titanium 1.7 wrote it.
     * Titanium 2 writes it first, which would change the text of every document written again.
     */
    public static Map<String, Object> withContextLast(Map<String, ?> document) {
        LinkedHashMap<String, Object> ordered = new LinkedHashMap<>(document);
        if (ordered.containsKey(Keywords.CONTEXT)) {
            ordered.putLast(Keywords.CONTEXT, ordered.get(Keywords.CONTEXT));
        }
        return ordered;
    }

    /**
     * What Titanium answers, as JSON.
     *
     * @throws IllegalArgumentException for a value that is not JSON
     */
    public static JsonValue toJson(Object value) {
        return switch (value) {
            case null -> JsonValue.NULL;
            case JsonValue json -> json;
            case Map<?, ?> map -> {
                var object = JSON.createObjectBuilder();
                map.forEach((key, member) -> object.add((String) key, toJson(member)));
                yield object.build();
            }
            case Collection<?> items -> {
                var array = JSON.createArrayBuilder();
                items.forEach(item -> array.add(toJson(item)));
                yield array.build();
            }
            case String string -> JSON.createValue(string);
            case Boolean truth -> truth.booleanValue() ? JsonValue.TRUE : JsonValue.FALSE;
            case BigDecimal decimal -> JSON.createValue(decimal);
            case BigInteger integer -> JSON.createValue(integer);
            case Double number -> JSON.createValue(number);
            case Float number -> JSON.createValue(number.doubleValue());
            case Number number -> JSON.createValue(number.longValue());
            default -> throw new IllegalArgumentException("Not a JSON value: " + value.getClass().getName());
        };
    }
}
