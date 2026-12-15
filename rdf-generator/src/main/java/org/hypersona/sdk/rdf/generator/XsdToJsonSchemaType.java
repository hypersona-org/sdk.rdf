package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.util.Values;

import java.util.List;

/**
 * Maps an XSD datatype IRI to its {@link LiteralDatatype} row's {@link JsonSchema}. A {@code null} datatype maps
 * to a plain {@code "string"} schema.
 */
final class XsdToJsonSchemaType {

    private XsdToJsonSchemaType() {}

    static JsonSchema schemaFor(String datatypeIri) {
        if (datatypeIri == null) {
            return JsonSchema.string();
        }
        var datatype = LiteralDatatype.of(Values.iri(datatypeIri));
        return switch (datatype.json()) {
            case TEXT -> JsonSchema.string();
            case TAGGED_TEXT -> taggedText();
            case BOOLEAN -> JsonSchema.builder().type("boolean").build();
            case INTEGER -> integer(datatype);
            case NUMBER -> JsonSchema.builder().type("number").build();
            case LEXICAL -> lexical(datatype);
            case LEXICAL_INTEGER -> JsonSchema.oneOf(List.of(integer(datatype), lexical(datatype)));
            case JSON -> JsonSchema.builder().build();
        };
    }

    private static JsonSchema taggedText() {
        var properties = JsonSchema.newPropertyMap();
        properties.put("@value", JsonSchema.string());
        properties.put("@language", JsonSchema.string());
        return JsonSchema.builder().type("object").properties(properties).required(List.of("@value", "@language")).build();
    }

    private static JsonSchema integer(LiteralDatatype datatype) {
        return JsonSchema.builder()
                .type("integer")
                .minimum(datatype.minimum().orElse(null))
                .maximum(datatype.maximum().orElse(null))
                .build();
    }

    private static JsonSchema lexical(LiteralDatatype datatype) {
        return JsonSchema.builder()
                .type("string")
                .pattern(datatype.pattern().orElse(null))
                .format(datatype.format().orElse(null))
                .build();
    }
}
