package org.hypersona.sdk.rdf.generator;

import jakarta.json.Json;
import jakarta.json.JsonBuilderFactory;

import java.util.Map;

/**
 * Constants shared by JSON Schema writers.
 */
final class JsonSchemaNodes {

    /** One factory for all builders: {@code Json.createObjectBuilder()} looks up the provider on every call. */
    static final JsonBuilderFactory BUILDERS = Json.createBuilderFactory(Map.of());

    static final String SCHEMA_URI = "https://json-schema.org/draft/2020-12/schema";
    static final String SCHEMA_FILE_SUFFIX = ".schema.json";

    private JsonSchemaNodes() {}
}
