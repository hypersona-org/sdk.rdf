package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates JSON-LD context documents from a {@link ParsedOntology}.
 *
 * <p>Each shape produces a <em>type-scoped</em> context (JSON-LD 1.1): the shape's
 * property mappings are nested inside its type alias, so they only activate when
 * a document declares {@code "@type": "<ShapeName>"}. This lets the type alias act
 * as the canonical short name for the shape — usable both in JSON-LD documents and
 * in the {@code @type} const of the corresponding JSON Schema.
 *
 * <pre>{@code
 * {
 *   "@context": {
 *     "Person": {
 *       "@id": "https://example.org/ontology#Person",
 *       "@context": {
 *         "name": "https://example.org/ontology#name",
 *         "address": { "@id": "...", "@type": "@id" }
 *       }
 *     }
 *   }
 * }
 * }</pre>
 */
public class JsonLdContextGenerator {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public List<Path> generate(ParsedOntology ontology, Path outputDir) throws IOException {
        var generatedFiles = new ArrayList<Path>();

        for (var shape : ontology.shapes()) {
            var json = generateContextJson(shape);
            var fileName = shape.name() + ".context.jsonld";
            var filePath = outputDir.resolve(fileName);
            Files.createDirectories(filePath.getParent());
            Files.writeString(filePath, json);
            generatedFiles.add(filePath);
        }

        return generatedFiles;
    }

    /**
     * Builds the context map for a shape. If the shape has a {@code targetClass},
     * the result is a single-entry map keyed by the shape's short name with a
     * type-scoped value carrying the property mappings. If no {@code targetClass}
     * is declared, falls back to a flat property-mapping context (no type scope).
     */
    Map<String, Object> buildContext(HsdShape shape) {
        var properties = buildPropertyMappings(shape);

        return shape.targetClass()
                .<Map<String, Object>>map(targetClass -> {
                    var typeScoped = new LinkedHashMap<String, Object>();
                    typeScoped.put("@id", targetClass);
                    if (!properties.isEmpty()) {
                        typeScoped.put("@context", properties);
                    }

                    var outer = new LinkedHashMap<String, Object>();
                    outer.put(shape.name(), typeScoped);
                    return outer;
                })
                .orElse(properties);
    }

    private Map<String, Object> buildPropertyMappings(HsdShape shape) {
        var mappings = new LinkedHashMap<String, Object>();
        for (var prop : shape.properties()) {
            prop.pathIri().ifPresent(path -> {
                if (prop.isNestedShape() || prop.isUri() || prop.isEnumeration() || prop.isUnion()) {
                    var propDef = new LinkedHashMap<String, String>();
                    propDef.put("@id", path);
                    propDef.put("@type", "@id");
                    mappings.put(prop.name(), propDef);
                } else {
                    mappings.put(prop.name(), path);
                }
            });
        }
        return mappings;
    }

    private String generateContextJson(HsdShape shape) throws IOException {
        var wrapper = new LinkedHashMap<String, Object>();
        wrapper.put("@context", buildContext(shape));
        return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(wrapper);
    }
}
