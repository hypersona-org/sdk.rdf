package org.hypersona.sdk.rdf.generator;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.Builder;
import lombok.Value;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Typed in-memory model of a single JSON Schema document (or fragment).
 *
 * <p>Most fields are {@code null}-by-default and Jackson omits them via
 * {@link JsonInclude.Include#NON_EMPTY}; the writers populate only what each
 * schema kind actually needs (a property body, an array wrapper, a $ref, a
 * top-level shape document, etc). The {@link #empty()} factory yields a JSON
 * {@code {}} — the JSON-LD-permissive "any value" schema.
 *
 * <p>{@code @JsonAutoDetect} is set to field-only access so Lombok's getters
 * stay invisible to Jackson — the {@code @JsonProperty} renames on fields are
 * the single source of truth for the wire format.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.ANY,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE
)
@JsonPropertyOrder({
        "$schema", "$id", "title", "type", "format",
        "const", "default", "enum",
        "minimum", "items", "minItems", "maxItems",
        "properties", "required", "oneOf", "$ref"
})
public class JsonSchema {

    @JsonProperty("$schema") String schemaUri;
    @JsonProperty("$id") String id;
    String title;
    String type;
    String format;

    @JsonProperty("const") Object constValue;
    @JsonProperty("default") Object defaultValue;
    @JsonProperty("enum") List<String> enumValues;

    Integer minimum;
    Integer minItems;
    Integer maxItems;

    JsonSchema items;
    Map<String, JsonSchema> properties;
    List<String> required;
    List<JsonSchema> oneOf;

    @JsonProperty("$ref") String ref;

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
