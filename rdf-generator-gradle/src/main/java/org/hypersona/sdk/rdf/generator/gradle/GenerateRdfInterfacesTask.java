package org.hypersona.sdk.rdf.generator.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.*;
import org.hypersona.sdk.rdf.generator.RdfGenerator;
import org.hypersona.sdk.rdf.generator.RdfGeneratorOptions;

import java.io.IOException;
import java.nio.file.Path;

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
        GeneratedOutputs.clearIfGenerated(outputDir, buildDir);
        GeneratedOutputs.clearIfGenerated(contextDir, buildDir);
        if (jsonSchemaDir != null) {
            GeneratedOutputs.clearIfGenerated(jsonSchemaDir, buildDir);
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
}
