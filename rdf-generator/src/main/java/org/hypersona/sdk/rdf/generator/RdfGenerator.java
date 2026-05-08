package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Facade that orchestrates the full generation pipeline:
 * parse ontology files → generate Java interfaces + enum classes + JSON-LD contexts
 * + JSON Schemas.
 */
public class RdfGenerator {

    private final OntologyParser parser;
    private final JavaInterfaceGenerator interfaceGenerator;
    private final JavaEnumGenerator enumGenerator;
    private final JsonLdContextGenerator contextGenerator;
    private final JsonSchemaGenerator jsonSchemaGenerator;
    private final RdfGeneratorOptions options;

    public RdfGenerator(RdfGeneratorOptions options) {
        this.options = options;
        this.parser = new OntologyParser();
        this.interfaceGenerator = new JavaInterfaceGenerator(
                options.packageName(), options.generateSetters());
        this.enumGenerator = new JavaEnumGenerator(options.packageName());
        this.contextGenerator = new JsonLdContextGenerator();
        this.jsonSchemaGenerator = new JsonSchemaGenerator();
    }

    /**
     * @deprecated use {@link #RdfGenerator(RdfGeneratorOptions)}.
     */
    @Deprecated(since = "2.3.0", forRemoval = false)
    public RdfGenerator(String packageName,
                        boolean generateJsonLdContexts,
                        boolean generateSetters,
                        boolean generateJsonSchema) {
        this(RdfGeneratorOptions.builder(packageName)
                .generateJsonLdContexts(generateJsonLdContexts)
                .generateSetters(generateSetters)
                .generateJsonSchema(generateJsonSchema)
                .build());
    }

    /**
     * @deprecated use {@link #RdfGenerator(RdfGeneratorOptions)}.
     */
    @Deprecated(since = "2.3.0", forRemoval = false)
    public RdfGenerator(String packageName, boolean generateJsonLdContexts, boolean generateSetters) {
        this(packageName, generateJsonLdContexts, generateSetters, false);
    }

    /**
     * @deprecated use {@link #RdfGenerator(RdfGeneratorOptions)}. This overload preserves
     * source and binary compatibility with 2.1.x callers.
     */
    @Deprecated(since = "2.2.0", forRemoval = false)
    public RdfGenerator(String packageName, boolean generateJsonLdContexts) {
        this(packageName, generateJsonLdContexts, false, false);
    }

    public ParsedOntology generate(Path sourceDir, Path outputDir, Path contextDir) throws IOException {
        return generate(sourceDir, outputDir, contextDir, null);
    }

    public ParsedOntology generate(Path sourceDir, Path outputDir, Path contextDir, Path jsonSchemaDir)
            throws IOException {
        var ontologyFiles = findOntologyFiles(sourceDir);
        var ontology = parser.parseAll(ontologyFiles);

        enumGenerator.generate(ontology, outputDir);
        interfaceGenerator.generate(ontology, outputDir);

        if (options.generateJsonLdContexts()) {
            contextGenerator.generate(ontology, contextDir);
        }

        if (options.generateJsonSchema() && jsonSchemaDir != null) {
            jsonSchemaGenerator.generate(ontology, jsonSchemaDir);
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
