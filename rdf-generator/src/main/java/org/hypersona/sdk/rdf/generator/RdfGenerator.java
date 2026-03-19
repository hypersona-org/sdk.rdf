package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.model.DomainModel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Facade that orchestrates the full generation pipeline:
 * parse ontology files → generate Java interfaces + JSON-LD contexts.
 */
public class RdfGenerator {

    private final OntologyParser parser;
    private final JavaInterfaceGenerator interfaceGenerator;
    private final JsonLdContextGenerator contextGenerator;
    private final boolean generateJsonLdContexts;

    public RdfGenerator(String packageName, boolean generateJsonLdContexts) {
        this.parser = new OntologyParser();
        this.interfaceGenerator = new JavaInterfaceGenerator(packageName);
        this.contextGenerator = new JsonLdContextGenerator();
        this.generateJsonLdContexts = generateJsonLdContexts;
    }

    /**
     * Runs the full generation pipeline.
     *
     * @param sourceDir  directory containing ontology files (*.ttl, *.nq, *.jsonld)
     * @param outputDir  root output directory for generated Java sources
     * @param contextDir root output directory for generated JSON-LD context files (may be same as outputDir)
     * @return the parsed domain model
     */
    public DomainModel generate(Path sourceDir, Path outputDir, Path contextDir) throws IOException {
        var ontologyFiles = findOntologyFiles(sourceDir);
        var model = parser.parseAll(ontologyFiles);

        interfaceGenerator.generate(model, outputDir);

        if (generateJsonLdContexts) {
            contextGenerator.generate(model, contextDir);
        }

        return model;
    }

    private List<Path> findOntologyFiles(Path sourceDir) throws IOException {
        if (!Files.isDirectory(sourceDir)) {
            throw new IllegalArgumentException("Source directory does not exist: " + sourceDir);
        }

        try (Stream<Path> walk = Files.walk(sourceDir)) {
            return walk
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        var name = p.getFileName().toString().toLowerCase();
                        return name.endsWith(".ttl")
                                || name.endsWith(".nq")
                                || name.endsWith(".jsonld");
                    })
                    .sorted()
                    .toList();
        }
    }
}
