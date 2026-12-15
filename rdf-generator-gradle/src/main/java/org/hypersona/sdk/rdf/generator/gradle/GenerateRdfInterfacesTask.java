package org.hypersona.sdk.rdf.generator.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.*;
import org.hypersona.sdk.rdf.generator.RdfGenerator;
import org.hypersona.sdk.rdf.generator.RdfGeneratorOptions;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Gradle task that runs the RDF generator: reads ontology files and produces
 * {@code @Rdf}-annotated Java interfaces and optionally JSON-LD context documents.
 */
@CacheableTask
public abstract class GenerateRdfInterfacesTask extends DefaultTask {

    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getSourceDir();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDir();

    @OutputDirectory
    @Optional
    public abstract DirectoryProperty getContextDir();

    @OutputDirectory
    @Optional
    public abstract DirectoryProperty getJsonSchemaDir();

    @Input
    public abstract Property<Boolean> getGenerateJsonLdContext();

    @Input
    public abstract Property<Boolean> getGenerateJsonSchema();

    @Input
    public abstract Property<String> getDefaultPackage();

    @Input
    public abstract Property<Boolean> getGenerateSetters();

    @TaskAction
    public void generate() throws IOException {
        var packageName = getDefaultPackage().get();
        var generateContexts = getGenerateJsonLdContext().get();
        var generateJsonSchema = getGenerateJsonSchema().get();
        var sourceDir = getSourceDir().get().getAsFile().toPath();
        var outputDir = getOutputDir().get().getAsFile().toPath();
        var contextDir = getContextDir().isPresent()
                ? getContextDir().get().getAsFile().toPath()
                : outputDir;
        var jsonSchemaDir = getJsonSchemaDir().isPresent()
                ? getJsonSchemaDir().get().getAsFile().toPath()
                : null;

        var buildDir = getProject().getLayout().getBuildDirectory().get().getAsFile().toPath();
        clearIfGenerated(outputDir, buildDir);
        clearIfGenerated(contextDir, buildDir);
        if (jsonSchemaDir != null) {
            clearIfGenerated(jsonSchemaDir, buildDir);
        }

        var options = RdfGeneratorOptions.builder(packageName)
                .generateJsonLdContexts(generateContexts)
                .generateSetters(getGenerateSetters().get())
                .generateJsonSchema(generateJsonSchema)
                .build();
        var generator = new RdfGenerator(options);
        var model = generator.generate(sourceDir, outputDir, contextDir, jsonSchemaDir);

        getLogger().lifecycle("RDF Generator: generated {} interface(s) and {} enumeration(s) from {}",
                model.shapes().size(), model.enumerations().size(), sourceDir);
    }

    /**
     * Empties an output directory before generating, so a shape removed from the ontology leaves no interface,
     * context or schema behind. Only a directory inside the build directory is cleared: one that points into the
     * sources keeps its files.
     */
    static void clearIfGenerated(Path dir, Path buildDir) throws IOException {
        var target = dir.toAbsolutePath().normalize();
        if (!target.startsWith(buildDir.toAbsolutePath().normalize()) || !Files.isDirectory(target)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(target)) {
            walk.sorted(Comparator.reverseOrder())
                    .filter(path -> !path.equals(target))
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
        }
    }
}
