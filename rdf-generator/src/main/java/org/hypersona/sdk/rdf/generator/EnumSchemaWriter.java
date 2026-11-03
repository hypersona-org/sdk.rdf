package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;

import java.util.ArrayList;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_FILE_SUFFIX;
import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_URI;

/**
 * Builds a {@link JsonSchema} for a single {@link HsdEnumeration}: a string that is a member's
 * short name, which the generated context maps to the member IRI, or a member IRI.
 */
final class EnumSchemaWriter {

    JsonSchema build(HsdEnumeration enumeration) {
        var values = new ArrayList<String>();
        for (var member : enumeration.members()) {
            values.add(member.name());
        }
        for (var member : enumeration.members()) {
            values.add(member.getId().toString());
        }
        return JsonSchema.builder()
                .schemaUri(SCHEMA_URI)
                .id(enumeration.name() + SCHEMA_FILE_SUFFIX)
                .title(enumeration.name())
                .type("string")
                .enumValues(values)
                .build();
    }
}
