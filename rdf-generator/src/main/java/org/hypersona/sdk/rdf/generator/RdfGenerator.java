package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Facade that orchestrates the full generation pipeline:
 * parse ontology files → generate Java interfaces + enum classes + JSON-LD contexts.
 */
public class RdfGenerator {

    private final OntologyParser parser;
    private final JavaInterfaceGenerator interfaceGenerator;
    private final JavaEnumGenerator enumGenerator;
    private final JsonLdContextGenerator contextGenerator;
    private final boolean generateJsonLdContexts;

    public RdfGenerator(String packageName, boolean generateJsonLdContexts, boolean generateSetters) {
        this.parser = new OntologyParser();
        this.interfaceGenerator = new JavaInterfaceGenerator(packageName, generateSetters);
        this.enumGenerator = new JavaEnumGenerator(packageName);
        this.contextGenerator = new JsonLdContextGenerator();
        this.generateJsonLdContexts = generateJsonLdContexts;
    }

    /**
     * @deprecated use {@link #RdfGenerator(String, boolean, boolean)} instead. This overload
     * preserves source and binary compatibility with 2.1.x callers. Delegates with
     * {@code generateSetters = false}.
     */
    @Deprecated(since = "2.2.0", forRemoval = false)
    public RdfGenerator(String packageName, boolean generateJsonLdContexts) {
        this(packageName, generateJsonLdContexts, false);
    }

    public ParsedOntology generate(Path sourceDir, Path outputDir, Path contextDir) throws IOException {
        var ontologyFiles = findOntologyFiles(sourceDir);
        var ontology = parser.parseAll(ontologyFiles);

        enumGenerator.generate(ontology, outputDir);
        interfaceGenerator.generate(ontology, outputDir);

        if (generateJsonLdContexts) {
            contextGenerator.generate(ontology, contextDir);
        }

        return ontology;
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
