package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.MinLengths;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_FILE_SUFFIX;
import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.SCHEMA_URI;

/**
 * Builds a {@link JsonSchema} for a single {@link HsdShape}.
 *
 * <p>Schemas are JSON-LD-framed: each shape carries {@code @context}, {@code @id}
 * and {@code @type}. The {@code @type} value is the shape's short name (matching the
 * type alias emitted by {@link JsonLdContextGenerator}), and the {@code @context}
 * property carries a {@code default} pointing at the IRIs declared via
 * {@code hsd:jsonLdContext}, including those inherited through {@code hsd:extends}
 * with parents first, so consumers can resolve the matching context without
 * out-of-band knowledge.
 *
 * <p>{@code @context}'s value-shape is left structurally unconstrained — the JSON-LD
 * spec permits a string IRI, an inline object, an array, or {@code null}, and forcing
 * one of those would be wrong. {@code additionalProperties} is left at JSON Schema's
 * default ({@code true}) since linked-data is open-world: any predicate may attach
 * to any subject.
 */
final class ShapeSchemaWriter {

    private static final Logger LOG = Logger.getLogger(ShapeSchemaWriter.class.getName());
    private static final String TYPE = "@type";

    JsonSchema build(HsdShape shape, JsonSchemaGenerator.GenerationContext ctx) {
        var properties = JsonSchema.newPropertyMap();
        var required = new ArrayList<String>();

        addFraming(shape, ctx.shapeIndex(), properties, required);
        collectProperties(shape, ctx, properties, required, new MinLengths(), new HashSet<>());

        return JsonSchema.builder()
                .schemaUri(SCHEMA_URI)
                .id(shape.name() + SCHEMA_FILE_SUFFIX)
                .title(shape.name())
                .type("object")
                .properties(properties)
                .required(required.isEmpty() ? null : required)
                .build();
    }

    /**
     * Adds the JSON-LD envelope properties: {@code @context} (unconstrained, with a
     * {@code default} drawn from the shape's {@code hsd:jsonLdContext} declarations,
     * including contexts inherited through {@code hsd:extends}, parent first),
     * {@code @id} (an IRI reference, so {@code ""} names the document's resource), and {@code @type} (locked to the shape's
     * short alias when a target class exists, otherwise an open URI string).
     */
    private void addFraming(HsdShape shape, Map<String, HsdShape> shapes,
                            Map<String, JsonSchema> properties, List<String> required) {
        properties.put("@context", contextSchema(shape, shapes));
        properties.put("@id", JsonSchema.idReference());

        if (shape.targetClass().isPresent()) {
            properties.put(TYPE, JsonSchema.builder().constValue(shape.name()).build());
            required.add(TYPE);
        } else {
            properties.put(TYPE, JsonSchema.uriString());
        }
    }

    private JsonSchema contextSchema(HsdShape shape, Map<String, HsdShape> shapes) {
        var declared = JsonLdContexts.flatten(shape, shapes);
        if (declared.isEmpty()) {
            return JsonSchema.empty();
        }
        // Single declared context → emit as a bare string default; multiple → array.
        // Both forms are valid JSON-LD @context values, so consumers can use whichever.
        Object defaultValue = declared.size() == 1 ? declared.get(0) : List.copyOf(declared);
        return JsonSchema.builder().defaultValue(defaultValue).build();
    }

    private void collectProperties(HsdShape shape,
                                   JsonSchemaGenerator.GenerationContext ctx,
                                   Map<String, JsonSchema> properties,
                                   List<String> required,
                                   MinLengths minLengths,
                                   Set<String> visited) {
        if (!visited.add(shape.getId().toString())) {
            return;
        }
        // Walk extends chain so child schemas surface inherited properties (mirrors
        // JavaInterfaceGenerator's superinterface chain).
        shape.extendsShape().ifPresent(parentIri -> {
            var parent = ctx.shapeIndex().get(parentIri);
            if (parent != null) {
                collectProperties(parent, ctx, properties, required, minLengths, visited);
            }
        });

        for (var prop : shape.properties()) {
            if (prop.pathIri().isEmpty()) continue;
            var name = prop.name();
            properties.put(name, buildProperty(shape, prop, minLengths.add(prop), ctx));
            if (prop.isRequired() && !required.contains(name)) {
                required.add(name);
            }
        }
    }

    JsonSchema buildProperty(HsdShape shape, HsdPropertyDef prop, Optional<Integer> minLength,
                             JsonSchemaGenerator.GenerationContext ctx) {
        var unbounded = resolveBody(shape, prop, ctx);
        var body = minLength.map(min -> withMinLength(prop, unbounded, min)).orElse(unbounded);
        var linksTo = linksTo(prop);

        if (!prop.isMultiValued()) {
            return linksTo == null ? body : body.toBuilder().description(linksTo).build();
        }

        var array = JsonSchema.builder()
                .type("array")
                .description(linksTo)
                .items(body);
        prop.minCount().ifPresent(min -> {
            if (min > 0) array.minItems(min);
        });
        prop.maxCount().ifPresent(max -> {
            if (max > 0) array.maxItems(max);
        });
        return array.build();
    }

    /**
     * {@code body} with the property's {@code hsd:minLength}, where a literal of the property is a JSON string. A link,
     * a choice, a nested shape and a union take no literal, so they have no minimum.
     */
    private static JsonSchema withMinLength(HsdPropertyDef prop, JsonSchema body, int minLength) {
        if (prop.isAnyValue()) {
            return body.toBuilder().minLength(minLength).build();
        }
        if (!prop.takesLiterals()) {
            return body;
        }
        return XsdToJsonSchemaType.withMinLength(body, prop.datatype().orElse(null), minLength);
    }

    /**
     * What a link points to, from its {@code hsd:class} (THU-552), as the property's {@code description}: JSON Schema
     * has no keyword for the class of a linked resource, and an annotation is ignored by validators. Null when the
     * property is no link or names no class.
     */
    static String linksTo(HsdPropertyDef prop) {
        if (!prop.isUri() || prop.isAnyValue() || prop.linkClasses().isEmpty()) {
            return null;
        }
        return "A link to a resource of class " + String.join(" or ", prop.linkClasses().stream().sorted().toList())
                + ".";
    }

    private JsonSchema resolveBody(HsdShape shape, HsdPropertyDef prop,
                                   JsonSchemaGenerator.GenerationContext ctx) {
        if (prop.isAnyValue()) {
            return JsonSchema.empty();
        }

        if (prop.isUnion()) {
            var unionName = ctx.unionPlan().unionNameFor(shape, prop);
            if (unionName == null) {
                LOG.log(Level.WARNING,
                        "Union property ''{0}'' on shape ''{1}'' resolved no members — falling back to uri string",
                        new Object[]{prop.name(), shape.name()});
                return JsonSchema.uriString();
            }
            return iriOrRef(unionName + SCHEMA_FILE_SUFFIX);
        }

        if (prop.isUri()) {
            return JsonSchema.uriString();
        }

        if (prop.isEnumeration()) {
            var enumRef = prop.enumerationRef();
            var enumeration = enumRef.map(ctx.enumerationIndex()::get).orElse(null);
            if (enumeration == null) {
                LOG.log(Level.WARNING,
                        "Enumeration ref ''{0}'' not found — falling back to uri string",
                        new Object[]{enumRef.orElse("<absent>")});
                return JsonSchema.uriString();
            }
            return JsonSchema.ref(enumeration.name() + SCHEMA_FILE_SUFFIX);
        }

        if (prop.isNestedShape()) {
            var refShape = prop.nodeShapeRef().map(ctx.shapeIndex()::get).orElse(null);
            if (refShape == null) {
                LOG.log(Level.WARNING,
                        "Nested-shape ref ''{0}'' not found — falling back to uri string",
                        new Object[]{prop.nodeShapeRef().orElse("<absent>")});
                return JsonSchema.uriString();
            }
            return iriOrRef(refShape.name() + SCHEMA_FILE_SUFFIX);
        }

        if (prop.isLiteral()) {
            return XsdToJsonSchemaType.schemaFor(prop.datatype().orElse(null));
        }

        return XsdToJsonSchemaType.schemaFor(null);
    }

    /**
     * Object-valued JSON-LD properties may appear either as a bare IRI string (a reference
     * to an entity defined elsewhere) or as an embedded object (an inline definition).
     * The schema accepts both via a {@code oneOf}.
     */
    private JsonSchema iriOrRef(String target) {
        return JsonSchema.oneOf(List.of(JsonSchema.uriString(), JsonSchema.ref(target)));
    }
}
