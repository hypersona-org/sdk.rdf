package org.hypersona.sdk.rdf.generator;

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

        for (var prop : shape.properties()) {
            prop.pathIri().ifPresent(path -> {
                if (prop.isNestedShape() || prop.isUri()) {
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

    private String generateContextJson(HsdShape shape) {
        var context = buildContext(shape);
        var sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"@context\": {\n");

        var entries = new ArrayList<>(context.entrySet());
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            var comma = (i < entries.size() - 1) ? "," : "";

            if (entry.getValue() instanceof Map<?, ?> map) {
                sb.append("    \"%s\": {\n".formatted(entry.getKey()));
                var mapEntries = new ArrayList<>(map.entrySet());
                for (int j = 0; j < mapEntries.size(); j++) {
                    var mapComma = (j < mapEntries.size() - 1) ? "," : "";
                    sb.append("      \"%s\": \"%s\"%s\n".formatted(
                            mapEntries.get(j).getKey(), mapEntries.get(j).getValue(), mapComma));
                }
                sb.append("    }%s\n".formatted(comma));
            } else {
                sb.append("    \"%s\": \"%s\"%s\n".formatted(
                        entry.getKey(), entry.getValue(), comma));
            }
        }

        sb.append("  }\n");
        sb.append("}\n");
        return sb.toString();
    }
}
