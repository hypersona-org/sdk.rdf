package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Queue;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.BUILDERS;
import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_FILE_SUFFIX;
import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_URI;

final class SchemaBundler {

    private static final String DEFS = "$defs";

    private final Map<String, JsonObject> definitions = new LinkedHashMap<>();

    SchemaBundler(Map<String, JsonObject> schemasByName) {
        schemasByName.forEach((name, schema) -> definitions.put(name,
                BUILDERS.createObjectBuilder(schema).remove("$schema").remove("$id").build()));
    }

    JsonObject bundle(String rootName) {
        var defs = new LinkedHashMap<String, JsonObject>();
        var pending = new ArrayDeque<String>();
        var root = BUILDERS.createObjectBuilder()
                .add("$schema", SCHEMA_URI)
                .add("$id", rootName + SCHEMA_FILE_SUFFIX);
        localize(definitions.get(rootName), rootName, defs, pending).forEach(root::add);
        while (!pending.isEmpty()) {
            var name = pending.poll();
            defs.put(name, localize(definitions.get(name), rootName, defs, pending).asJsonObject());
        }
        if (!defs.isEmpty()) {
            var defsJson = BUILDERS.createObjectBuilder();
            defs.forEach(defsJson::add);
            root.add(DEFS, defsJson);
        }
        return root.build();
    }

    private static JsonObject localize(JsonObject schema, String rootName,
                                       Map<String, JsonObject> defs, Queue<String> pending) {
        var result = BUILDERS.createObjectBuilder();
        schema.forEach((key, value) -> {
            if (key.equals("$ref")) {
                result.add(key, localRef(((JsonString) value).getString(), rootName, defs, pending));
            } else {
                result.add(key, localize(value, rootName, defs, pending));
            }
        });
        return result.build();
    }

    private static JsonValue localize(JsonValue value, String rootName,
                                      Map<String, JsonObject> defs, Queue<String> pending) {
        return switch (value) {
            case JsonObject object -> localize(object, rootName, defs, pending);
            case JsonArray array -> {
                var result = BUILDERS.createArrayBuilder();
                array.forEach(item -> result.add(localize(item, rootName, defs, pending)));
                yield result.build();
            }
            default -> value;
        };
    }

    private static String localRef(String fileRef, String rootName,
                                   Map<String, JsonObject> defs, Queue<String> pending) {
        var name = fileRef.substring(0, fileRef.length() - SCHEMA_FILE_SUFFIX.length());
        if (name.equals(rootName)) {
            return "#";
        }
        if (!defs.containsKey(name) && !pending.contains(name)) {
            pending.add(name);
        }
        return "#/" + DEFS + "/" + name;
    }
}
