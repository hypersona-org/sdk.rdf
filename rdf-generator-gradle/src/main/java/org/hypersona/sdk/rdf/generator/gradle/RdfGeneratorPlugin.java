package org.hypersona.sdk.rdf.generator.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.SourceSet;

/**
 * Gradle plugin that registers the {@code rdfGenerator} extension and
 * the {@code generateRdfInterfaces} task.
 * <p>
 * When the Java plugin is present, the generated sources are automatically
 * wired into the main source set so they are compiled alongside hand-written code.
 */
public class RdfGeneratorPlugin implements Plugin<Project> {

    @Override
    public void apply(Project project) {
        var extension = project.getExtensions()
                .create("rdfGenerator", RdfGeneratorExtension.class);

        // Set defaults
        extension.getSourceDir().convention(
                project.getLayout().getProjectDirectory().dir("src/main/ontology"));
        extension.getOutputDir().convention(
                project.getLayout().getBuildDirectory().dir("generated/sources/rdf"));
        extension.getContextDir().convention(
                project.getLayout().getBuildDirectory().dir("generated/resources/rdf"));
        extension.getJsonSchemaDir().convention(
                project.getLayout().getBuildDirectory().dir("generated/resources/jsonschema"));
        extension.getGenerateJsonLdContext().convention(true);
        extension.getGenerateJsonSchema().convention(false);
        extension.getDefaultPackage().convention("org.example.domain");
        extension.getGenerateSetters().convention(false);

        var generateTask = project.getTasks().register("generateRdfInterfaces",
                GenerateRdfInterfacesTask.class, task -> {
                    task.setGroup("code generation");
                    task.setDescription("Generates @Rdf-annotated Java interfaces from domain ontology files.");
                    task.getSourceDir().set(extension.getSourceDir());
                    task.getOutputDir().set(extension.getOutputDir());
                    task.getContextDir().set(extension.getContextDir());
                    task.getJsonSchemaDir().set(extension.getJsonSchemaDir());
                    task.getGenerateJsonLdContext().set(extension.getGenerateJsonLdContext());
                    task.getGenerateJsonSchema().set(extension.getGenerateJsonSchema());
                    task.getDefaultPackage().set(extension.getDefaultPackage());
                    task.getGenerateSetters().set(extension.getGenerateSetters());
                });

        // Wire generated sources into main source set when Java plugin is present
        project.getPlugins().withType(JavaPlugin.class, javaPlugin -> {
            var sourceSets = project.getExtensions()
                    .getByType(JavaPluginExtension.class).getSourceSets();
            sourceSets.named(SourceSet.MAIN_SOURCE_SET_NAME, sourceSet -> {
                sourceSet.getJava().srcDir(extension.getOutputDir());
                sourceSet.getResources().srcDir(extension.getContextDir());
                sourceSet.getResources().srcDir(extension.getJsonSchemaDir());
            });

            project.getTasks().named("compileJava", task ->
                    task.dependsOn(generateTask));
        });
    }
}
