package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import lombok.Builder;
import lombok.Value;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.BUILDERS;

/**
 * Typed in-memory model of a single JSON Schema document (or fragment).
 * The {@link #empty()} factory yields a JSON {@code {}}, the JSON-LD-permissive
 * "any value" schema.
 */
@Value
@Builder(toBuilder = true)
public class JsonSchema {

    private static final String STRING = "string";

    String schemaUri;
    String id;
    String title;
    String description;
    String type;
    String format;
    String pattern;

    Object constValue;
    Object defaultValue;
    List<String> enumValues;
    JsonSchema not;

    BigInteger minimum;
    BigInteger maximum;
    Integer minLength;
    Integer minItems;
    Integer maxItems;

    JsonSchema items;
    Map<String, JsonSchema> properties;
    List<String> required;
    List<JsonSchema> oneOf;

    String ref;

    JsonObject toJson() {
        var json = BUILDERS.createObjectBuilder();
        add(json, "$schema", schemaUri);
        add(json, "$id", id);
        add(json, "title", title);
        add(json, "description", description);
        add(json, "type", type);
        add(json, "format", format);
        add(json, "pattern", pattern);
        add(json, "const", constValue);
        add(json, "default", defaultValue);
        if (enumValues != null) {
            json.add("enum", BUILDERS.createArrayBuilder(enumValues));
        }
        if (not != null) {
            json.add("not", not.toJson());
        }
        add(json, "minimum", minimum);
        add(json, "maximum", maximum);
        add(json, "minLength", minLength);
        if (items != null) {
            json.add("items", items.toJson());
        }
        add(json, "minItems", minItems);
        add(json, "maxItems", maxItems);
        if (properties != null && !properties.isEmpty()) {
            var props = BUILDERS.createObjectBuilder();
            properties.forEach((name, schema) -> props.add(name, schema.toJson()));
            json.add("properties", props);
        }
        add(json, "required", required);
        if (oneOf != null && !oneOf.isEmpty()) {
            var alternatives = BUILDERS.createArrayBuilder();
            oneOf.forEach(schema -> alternatives.add(schema.toJson()));
            json.add("oneOf", alternatives);
        }
        add(json, "$ref", ref);
        return json.build();
    }

    private static void add(JsonObjectBuilder json, String key, Object value) {
        switch (value) {
            case null -> {
                // An absent value is left out of the schema.
            }
            case String s when s.isEmpty() -> {
                // An empty string is left out of the schema.
            }
            case List<?> list when list.isEmpty() -> {
                // An empty list is left out of the schema.
            }
            case String s -> json.add(key, s);
            case Integer i -> json.add(key, i);
            case BigInteger i -> json.add(key, i);
            case List<?> list -> json.add(key, BUILDERS.createArrayBuilder(list));
            default -> throw new IllegalArgumentException("Unsupported JSON Schema value: " + value);
        }
    }

    /**
     * The empty schema {@code {}} — matches anything. JSON-LD's {@code @context}
     * uses this since the value can be a string IRI, an inline object, or an array.
     */
    public static JsonSchema empty() {
        return JsonSchema.builder().build();
    }

    public static JsonSchema string() {
        return JsonSchema.builder().type(STRING).build();
    }

    public static JsonSchema uriString() {
        return JsonSchema.builder().type(STRING).format("uri").build();
    }

    /**
     * A JSON-LD {@code @id}: an IRI reference, resolved against the document's base (JSON-LD 1.1, RFC 3986), so
     * {@code ""} names the document's own resource. {@code uri-reference}, not {@code iri-reference}, because common
     * validators such as ajv-formats know only the former.
     */
    public static JsonSchema idReference() {
        return JsonSchema.builder().type(STRING).format("uri-reference").build();
    }

    public static JsonSchema ref(String target) {
        return JsonSchema.builder().ref(target).build();
    }

    public static JsonSchema oneOf(List<JsonSchema> alternatives) {
        return JsonSchema.builder().oneOf(alternatives).build();
    }

    /**
     * Mutable property bag for incremental construction by the writers — preserves
     * insertion order for stable output.
     */
    public static Map<String, JsonSchema> newPropertyMap() {
        return new LinkedHashMap<>();
    }
}
