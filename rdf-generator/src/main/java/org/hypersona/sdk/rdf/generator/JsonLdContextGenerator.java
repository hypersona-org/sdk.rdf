package org.hypersona.sdk.rdf.generator;

import tools.jackson.databind.ObjectMapper;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates JSON-LD context documents from a {@link ParsedOntology}.
 * <p>
 * For each shape, a context is produced mapping property names to their predicate IRIs,
 * with {@code @type: @id} for nested shapes and URI references.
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

    Map<String, Object> buildContext(HsdShape shape) {
        var context = new LinkedHashMap<String, Object>();

        shape.targetClass().ifPresent(tc -> context.put(shape.name(), tc));

        for (var prop : shape.properties()) {
            prop.pathIri().ifPresent(path -> {
                if (prop.isNestedShape() || prop.isUri() || prop.isEnumeration() || prop.isUnion()) {
                    var propDef = new LinkedHashMap<String, String>();
                    propDef.put("@id", path);
                    propDef.put("@type", "@id");
                    context.put(prop.name(), propDef);
                } else {
                    context.put(prop.name(), path);
                }
            });
        }

        return context;
    }

    private String generateContextJson(HsdShape shape) throws IOException {
        var wrapper = new LinkedHashMap<String, Object>();
        wrapper.put("@context", buildContext(shape));
        return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(wrapper);
    }
}
