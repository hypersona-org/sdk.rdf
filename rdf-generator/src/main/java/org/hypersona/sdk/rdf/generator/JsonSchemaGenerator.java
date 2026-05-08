package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Generates JSON Schema (Draft 2020-12) documents from a {@link ParsedOntology}.
 * <p>
 * Two variants are emitted side-by-side under sub-directories of the output dir:
 * <ul>
 *     <li>{@code plain/} — schemas for "ordinary" JSON: properties keyed by their term
 *         (matching the JSON-LD context), no JSON-LD framing keywords. Suitable for
 *         MCP tool I/O.</li>
 *     <li>{@code jsonld/} — schemas extended with {@code @context}, {@code @id} and
 *         {@code @type}; nested-shape and union properties additionally accept a bare
 *         IRI string in lieu of an embedded object.</li>
 * </ul>
 * One file per resource is produced: {@code <ShapeName>.schema.json},
 * {@code <EnumName>.schema.json}, and one {@code <ShapeName><PropName>Value.schema.json}
 * per synthetic union computed by {@link UnionPlan}.
 */
public class JsonSchemaGenerator {

    private static final Logger LOG = Logger.getLogger(JsonSchemaGenerator.class.getName());

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String SCHEMA_URI = "https://json-schema.org/draft/2020-12/schema";
    private static final String SCHEMA_FILE_SUFFIX = ".schema.json";
    private static final String KEY_SCHEMA = "$schema";
    private static final String KEY_TITLE = "title";
    private static final String KEY_FORMAT = "format";
    private static final String KEY_TYPE_JSON_LD = "@type";
    private static final String TYPE_STRING = "string";

    enum Variant {
        PLAIN("plain"),
        JSON_LD("jsonld");

        final String dirName;

        Variant(String dirName) {
            this.dirName = dirName;
        }
    }

    public List<Path> generate(ParsedOntology ontology, Path outputDir) throws IOException {
        var shapeIndex = ontology.shapesByIri();
        var enumerationIndex = ontology.enumerationsByIri();
        var unionPlan = UnionPlan.build(ontology, shapeIndex);
        var generated = new ArrayList<Path>();

        for (var variant : Variant.values()) {
            var variantDir = outputDir.resolve(variant.dirName);
            Files.createDirectories(variantDir);

            for (var shape : ontology.shapes()) {
                var doc = buildShapeSchema(shape, shapeIndex, enumerationIndex, unionPlan, variant);
                generated.add(write(variantDir, shape.name() + SCHEMA_FILE_SUFFIX, doc));
            }
            for (var enumeration : ontology.enumerations()) {
                var doc = buildEnumSchema(enumeration, variant);
                generated.add(write(variantDir, enumeration.name() + SCHEMA_FILE_SUFFIX, doc));
            }
            for (var union : unionPlan.unions()) {
                var doc = buildUnionSchema(union);
                generated.add(write(variantDir, union.name() + SCHEMA_FILE_SUFFIX, doc));
            }
        }

        return generated;
    }

    Map<String, Object> buildShapeSchema(HsdShape shape,
                                         Map<String, HsdShape> shapeIndex,
                                         Map<String, HsdEnumeration> enumerationIndex,
                                         UnionPlan unionPlan,
                                         Variant variant) {
        var schema = new LinkedHashMap<String, Object>();
        schema.put(KEY_SCHEMA, SCHEMA_URI);
        shape.targetClass().ifPresent(tc -> schema.put("$id", tc));
        schema.put(KEY_TITLE, shape.name());
        schema.put("type", "object");

        var properties = new LinkedHashMap<String, Object>();
        var required = new ArrayList<String>();

        if (variant == Variant.JSON_LD) {
            addJsonLdFramingProperties(shape, properties, required);
        }

        collectShapeProperties(shape, shapeIndex, enumerationIndex, unionPlan, variant,
                properties, required);

        schema.put("properties", properties);
        if (!required.isEmpty()) {
            schema.put("required", required);
        }
        schema.put("additionalProperties", false);
        return schema;
    }

    private void addJsonLdFramingProperties(HsdShape shape,
                                            Map<String, Object> properties,
                                            List<String> required) {
        properties.put("@context", Map.of("type", TYPE_STRING));
        properties.put("@id", Map.of("type", TYPE_STRING, KEY_FORMAT, "uri"));

        var typeSchema = new LinkedHashMap<String, Object>();
        var targetClass = shape.targetClass().orElse(null);
        if (targetClass != null) {
            typeSchema.put("const", targetClass);
            properties.put(KEY_TYPE_JSON_LD, typeSchema);
            required.add(KEY_TYPE_JSON_LD);
        } else {
            typeSchema.put("type", TYPE_STRING);
            typeSchema.put(KEY_FORMAT, "uri");
            properties.put(KEY_TYPE_JSON_LD, typeSchema);
        }
    }

    private void collectShapeProperties(HsdShape shape,
                                        Map<String, HsdShape> shapeIndex,
                                        Map<String, HsdEnumeration> enumerationIndex,
                                        UnionPlan unionPlan,
                                        Variant variant,
                                        Map<String, Object> properties,
                                        List<String> required) {
        // Walk extends chain so child schemas surface inherited properties (mirrors
        // JavaInterfaceGenerator's superinterface chain).
        shape.extendsShape().ifPresent(parentIri -> {
            var parent = shapeIndex.get(parentIri);
            if (parent != null) {
                collectShapeProperties(parent, shapeIndex, enumerationIndex, unionPlan, variant,
                        properties, required);
            }
        });

        for (var prop : shape.properties()) {
            if (prop.pathIri().isEmpty()) continue;
            var name = prop.name();
            properties.put(name, buildPropertySchema(shape, prop, shapeIndex, enumerationIndex,
                    unionPlan, variant));
            if (prop.isRequired() && !required.contains(name)) {
                required.add(name);
            }
        }
    }

    Map<String, Object> buildPropertySchema(HsdShape shape, HsdPropertyDef prop,
                                            Map<String, HsdShape> shapeIndex,
                                            Map<String, HsdEnumeration> enumerationIndex,
                                            UnionPlan unionPlan,
                                            Variant variant) {
        var body = resolveBody(shape, prop, shapeIndex, enumerationIndex, unionPlan, variant);

        if (!prop.isMultiValued()) {
            return body;
        }

        var array = new LinkedHashMap<String, Object>();
        array.put("type", "array");
        array.put("items", body);
        prop.minCount().ifPresent(min -> {
            if (min > 0) array.put("minItems", min);
        });
        prop.maxCount().ifPresent(max -> {
            if (max > 0) array.put("maxItems", max);
        });
        return array;
    }

    private Map<String, Object> resolveBody(HsdShape shape, HsdPropertyDef prop,
                                            Map<String, HsdShape> shapeIndex,
                                            Map<String, HsdEnumeration> enumerationIndex,
                                            UnionPlan unionPlan,
                                            Variant variant) {
        if (prop.isUnion()) {
            var unionName = unionPlan.unionNameFor(shape, prop);
            if (unionName == null) {
                LOG.log(Level.WARNING,
                        "Union property ''{0}'' on shape ''{1}'' resolved no members — falling back to string",
                        new Object[]{prop.name(), shape.name()});
                return literalSchema(null);
            }
            return refOrIri(unionName + SCHEMA_FILE_SUFFIX, variant);
        }

        if (prop.isUri()) {
            var s = new LinkedHashMap<String, Object>();
            s.put("type", TYPE_STRING);
            s.put(KEY_FORMAT, "uri");
            return s;
        }

        if (prop.isEnumeration()) {
            var enumRef = prop.enumerationRef();
            var enumeration = enumRef.map(enumerationIndex::get).orElse(null);
            if (enumeration == null) {
                LOG.log(Level.WARNING,
                        "Enumeration ref ''{0}'' not found — falling back to uri string",
                        new Object[]{enumRef.orElse("<absent>")});
                var fallback = new LinkedHashMap<String, Object>();
                fallback.put("type", TYPE_STRING);
                fallback.put(KEY_FORMAT, "uri");
                return fallback;
            }
            return ref(enumeration.name() + SCHEMA_FILE_SUFFIX);
        }

        if (prop.isNestedShape()) {
            var refShape = prop.nodeShapeRef().map(shapeIndex::get).orElse(null);
            if (refShape == null) {
                return literalSchema(null);
            }
            return refOrIri(refShape.name() + SCHEMA_FILE_SUFFIX, variant);
        }

        if (prop.isLiteral()) {
            return literalSchema(prop.datatype().orElse(null));
        }

        return literalSchema(null);
    }

    private Map<String, Object> ref(String target) {
        var r = new LinkedHashMap<String, Object>();
        r.put("$ref", target);
        return r;
    }

    /**
     * Plain variant: a plain {@code $ref}. Framed variant: {@code oneOf} of either an
     * IRI string or the referenced object — JSON-LD compact form lets either appear.
     */
    private Map<String, Object> refOrIri(String target, Variant variant) {
        if (variant == Variant.PLAIN) {
            return ref(target);
        }
        var iri = new LinkedHashMap<String, Object>();
        iri.put("type", TYPE_STRING);
        iri.put(KEY_FORMAT, "uri");
        var oneOf = new LinkedHashMap<String, Object>();
        oneOf.put("oneOf", List.of(iri, ref(target)));
        return oneOf;
    }

    private Map<String, Object> literalSchema(String datatypeIri) {
        var s = new LinkedHashMap<String, Object>();
        if (datatypeIri == null) {
            s.put("type", TYPE_STRING);
            return s;
        }
        switch (datatypeIri) {
            case HsdVocabulary.XSD_STRING -> s.put("type", TYPE_STRING);
            case HsdVocabulary.XSD_INTEGER, HsdVocabulary.XSD_INT -> s.put("type", "integer");
            case HsdVocabulary.XSD_NON_NEGATIVE_INTEGER -> {
                s.put("type", "integer");
                s.put("minimum", 0);
            }
            case HsdVocabulary.XSD_BOOLEAN -> s.put("type", "boolean");
            case HsdVocabulary.XSD_DATE_TIME -> {
                s.put("type", TYPE_STRING);
                s.put(KEY_FORMAT, "date-time");
            }
            default -> s.put("type", TYPE_STRING);
        }
        return s;
    }

    Map<String, Object> buildEnumSchema(HsdEnumeration enumeration, Variant variant) {
        var schema = new LinkedHashMap<String, Object>();
        schema.put(KEY_SCHEMA, SCHEMA_URI);
        schema.put("$id", enumeration.getId());
        schema.put(KEY_TITLE, enumeration.name());
        schema.put("type", TYPE_STRING);
        if (variant == Variant.JSON_LD) {
            schema.put(KEY_FORMAT, "uri");
        }
        var values = new ArrayList<String>();
        for (var member : enumeration.members()) {
            values.add(variant == Variant.PLAIN ? member.name() : member.getId());
        }
        schema.put("enum", values);
        return schema;
    }

    Map<String, Object> buildUnionSchema(UnionPlan.Union union) {
        var schema = new LinkedHashMap<String, Object>();
        schema.put(KEY_SCHEMA, SCHEMA_URI);
        schema.put(KEY_TITLE, union.name());
        var oneOf = new ArrayList<Map<String, Object>>();
        for (var member : union.memberSimpleNames()) {
            oneOf.add(ref(member + SCHEMA_FILE_SUFFIX));
        }
        schema.put("oneOf", oneOf);
        return schema;
    }

    private Path write(Path dir, String filename, Map<String, Object> document) throws IOException {
        var path = dir.resolve(filename);
        var json = MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(document);
        Files.writeString(path, json);
        return path;
    }
}
