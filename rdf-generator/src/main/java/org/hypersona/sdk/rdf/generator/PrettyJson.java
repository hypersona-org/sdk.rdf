package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonStructure;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes generated JSON files with Jackson's default pretty printer. It prints a parsed tree,
 * never a bean, so it runs with the jackson-annotations 2.21 that Quarkus 3.40 apps enforce.
 */
final class PrettyJson {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private PrettyJson() {}

    static Path write(Path file, JsonStructure json) throws IOException {
        Files.writeString(file, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(MAPPER.readTree(json.toString())));
        return file;
    }
}
