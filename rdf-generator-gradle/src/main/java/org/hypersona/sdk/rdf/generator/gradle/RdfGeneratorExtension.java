package org.hypersona.sdk.rdf.generator.gradle;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;

/**
 * Configuration extension for the RDF Generator Gradle plugin.
 *
 * <pre>{@code
 * rdfGenerator {
 *     sourceDir = file("src/main/ontology")
 *     outputDir = layout.buildDirectory.dir("generated/sources/rdf")
 *     contextDir = layout.buildDirectory.dir("generated/resources/rdf")
 *     generateJsonLdContext = true
 *     defaultPackage = "com.example.domain"
 * }
 * }</pre>
 */
public interface RdfGeneratorExtension {

    /** Directory containing ontology files (*.ttl, *.nq, *.jsonld). */
    DirectoryProperty getSourceDir();

    /** Output directory for generated Java source files. */
    DirectoryProperty getOutputDir();

    /** Output directory for generated JSON-LD context files. */
    DirectoryProperty getContextDir();

    /** Whether to generate JSON-LD context documents alongside interfaces. */
    Property<Boolean> getGenerateJsonLdContext();

    /** Default Java package for generated interfaces. */
    Property<String> getDefaultPackage();

    /** Whether to generate setter methods alongside getters. */
    Property<Boolean> getGenerateSetters();
}
