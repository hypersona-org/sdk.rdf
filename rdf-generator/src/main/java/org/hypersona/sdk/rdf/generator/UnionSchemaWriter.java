package org.hypersona.sdk.rdf.generator;

import java.util.ArrayList;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_FILE_SUFFIX;
import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_URI;

/**
 * Builds a {@link JsonSchema} for a synthetic {@link UnionPlan.Union}: a {@code oneOf}
 * across the union's member shape schema files.
 */
final class UnionSchemaWriter {

    JsonSchema build(UnionPlan.Union union) {
        var oneOf = new ArrayList<JsonSchema>();
        for (var member : union.memberSimpleNames()) {
            oneOf.add(JsonSchema.ref(member + SCHEMA_FILE_SUFFIX));
        }
        return JsonSchema.builder()
                .schemaUri(SCHEMA_URI)
                .id(union.name() + SCHEMA_FILE_SUFFIX)
                .title(union.name())
                .oneOf(oneOf)
                .build();
    }
}
