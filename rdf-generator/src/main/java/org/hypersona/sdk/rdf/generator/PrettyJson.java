package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonArray;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes generated JSON files with Jackson's default pretty printer. It prints a Jackson tree,
 * never a bean, so it runs with the jackson-annotations 2.21 that Quarkus 3.40 apps enforce.
 */
final class PrettyJson {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();
    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private PrettyJson() {}

    static Path write(Path file, JsonObject json) throws IOException {
        Files.writeString(file, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(node(json)));
        return file;
    }

    private static JsonNode node(JsonValue value) {
        return switch (value) {
            case JsonObject object -> {
                var node = NODES.objectNode();
                object.forEach((key, child) -> node.set(key, node(child)));
                yield node;
            }
            case JsonArray array -> {
                var node = NODES.arrayNode();
                array.forEach(child -> node.add(node(child)));
                yield node;
            }
            case JsonString string -> NODES.stringNode(string.getString());
            case JsonNumber number -> number.isIntegral()
                    ? NODES.numberNode(number.bigIntegerValue())
                    : NODES.numberNode(number.bigDecimalValue());
            default -> switch (value.getValueType()) {
                case TRUE -> NODES.booleanNode(true);
                case FALSE -> NODES.booleanNode(false);
                default -> NODES.nullNode();
            };
        };
    }
}
