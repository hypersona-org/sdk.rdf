package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;

import java.util.ArrayList;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_FILE_SUFFIX;
import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_URI;

/**
 * Builds a {@link JsonSchema} for a single {@link HsdEnumeration}: a URI-formatted
 * string constrained to the enumeration's member IRIs. Pair with the matching
 * type-scoped JSON-LD context to use member short names instead of full IRIs.
 */
final class EnumSchemaWriter {

    JsonSchema build(HsdEnumeration enumeration) {
        var values = new ArrayList<String>();
        for (var member : enumeration.members()) {
            values.add(member.getId().toString());
        }
        return JsonSchema.builder()
                .schemaUri(SCHEMA_URI)
                .id(enumeration.name() + SCHEMA_FILE_SUFFIX)
                .title(enumeration.name())
                .type("string")
                .format("uri")
                .enumValues(values)
                .build();
    }

    /**
     * Builds the schema for documents written with the generated context: a string that is
     * either a member's short name (a context term) or a member IRI.
     */
    JsonSchema buildWithMemberTerms(HsdEnumeration enumeration) {
        var values = new ArrayList<String>();
        for (var member : enumeration.members()) {
            values.add(member.name());
        }
        for (var member : enumeration.members()) {
            values.add(member.getId().toString());
        }
        return JsonSchema.builder()
                .title(enumeration.name())
                .type("string")
                .enumValues(values)
                .build();
    }
}
