package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.model.DomainModel;
import org.hypersona.sdk.rdf.generator.model.PropertyDefinition;
import org.hypersona.sdk.rdf.generator.model.ShapeDefinition;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates JSON-LD context documents from a {@link DomainModel}.
 * <p>
 * For each shape, a context is produced mapping property names (from rdfs:label / hsd:name)
 * to their predicate IRIs (hsd:path), and including the {@code @type} mapping from
 * {@code hsd:targetClass}.
 */
public class JsonLdContextGenerator {

    /**
     * Generates JSON-LD context files for all shapes in the domain model.
     *
     * @param model     the parsed domain model
     * @param outputDir the root output directory for generated context files
     * @return list of generated file paths
     */
    public List<Path> generate(DomainModel model, Path outputDir) throws IOException {
        var generatedFiles = new ArrayList<Path>();

        for (var shape : model.shapes()) {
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
     * Builds a context map for a shape (exposed for testing).
     */
    Map<String, Object> buildContext(ShapeDefinition shape) {
        var context = new LinkedHashMap<String, Object>();

        for (var prop : shape.properties()) {
            if (prop.pathIri() != null) {
                if (prop.isNestedShape() || prop.isUri()) {
                    var propDef = new LinkedHashMap<String, String>();
                    propDef.put("@id", prop.pathIri());
                    propDef.put("@type", "@id");
                    context.put(prop.name(), propDef);
                } else {
                    context.put(prop.name(), prop.pathIri());
                }
            }
        }

        return context;
    }

    private String generateContextJson(ShapeDefinition shape) {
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
