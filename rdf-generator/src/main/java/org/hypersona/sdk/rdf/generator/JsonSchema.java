package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import lombok.Builder;
import lombok.Value;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.BUILDERS;

/**
 * Typed in-memory model of a single JSON Schema document (or fragment).
 *
 * <p>Most fields are {@code null}-by-default and {@link #toJson()} omits null and
 * empty values; the writers populate only what each schema kind actually needs
 * (a property body, an array wrapper, a $ref, a top-level shape document, etc).
 * The {@link #empty()} factory yields a JSON {@code {}}, the JSON-LD-permissive
 * "any value" schema.
 */
@Value
@Builder
public class JsonSchema {

    String schemaUri;
    String id;
    String title;
    String type;
    String format;

    Object constValue;
    Object defaultValue;
    List<String> enumValues;

    Integer minimum;
    Integer minItems;
    Integer maxItems;

    JsonSchema items;
    Map<String, JsonSchema> properties;
    List<String> required;
    List<JsonSchema> oneOf;

    String ref;

    /**
     * Returns this schema as a JSON object, keys in a fixed order, null and empty values left out.
     */
    JsonObject toJson() {
        var json = BUILDERS.createObjectBuilder();
        add(json, "$schema", schemaUri);
        add(json, "$id", id);
        add(json, "title", title);
        add(json, "type", type);
        add(json, "format", format);
        add(json, "const", constValue);
        add(json, "default", defaultValue);
        add(json, "enum", enumValues);
        add(json, "minimum", minimum);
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
            case null -> { }
            case String s when s.isEmpty() -> { }
            case List<?> list when list.isEmpty() -> { }
            case String s -> json.add(key, s);
            case Integer i -> json.add(key, i);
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
        return JsonSchema.builder().type("string").build();
    }

    public static JsonSchema uriString() {
        return JsonSchema.builder().type("string").format("uri").build();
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
