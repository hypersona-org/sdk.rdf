package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;

/**
 * Maps XSD datatype IRIs to a {@link JsonSchema} fragment.
 *
 * <p>Concentrates the XSD knowledge that previously lived inline in
 * {@link JsonSchemaGenerator}; unrecognised IRIs (and {@code null}) fall back
 * to a plain {@code "string"} schema.
 */
final class XsdToJsonSchemaType {

    private XsdToJsonSchemaType() {}

    static JsonSchema schemaFor(String datatypeIri) {
        if (datatypeIri == null) {
            return JsonSchema.string();
        }
        return switch (datatypeIri) {
            case HsdVocabulary.XSD_STRING -> JsonSchema.string();
            case HsdVocabulary.XSD_INTEGER, HsdVocabulary.XSD_INT ->
                    JsonSchema.builder().type("integer").build();
            case HsdVocabulary.XSD_NON_NEGATIVE_INTEGER ->
                    JsonSchema.builder().type("integer").minimum(0).build();
            case HsdVocabulary.XSD_BOOLEAN ->
                    JsonSchema.builder().type("boolean").build();
            case HsdVocabulary.XSD_DATE_TIME ->
                    JsonSchema.builder().type("string").format("date-time").build();
            default -> JsonSchema.string();
        };
    }
}
