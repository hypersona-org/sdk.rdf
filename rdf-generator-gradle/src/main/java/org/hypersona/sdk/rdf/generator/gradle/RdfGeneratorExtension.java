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
 *     jsonSchemaDir = layout.buildDirectory.dir("generated/resources/jsonschema")
 *     generateJsonLdContext = true
 *     generateJsonSchema = false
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

    /**
     * Output directory for generated JSON Schema documents. Two sub-directories are
     * written: {@code plain/} for term-keyed schemas suitable for MCP tool I/O, and
     * {@code jsonld/} for JSON-LD-framed variants.
     */
    DirectoryProperty getJsonSchemaDir();

    /** Whether to generate JSON-LD context documents alongside interfaces. */
    Property<Boolean> getGenerateJsonLdContext();

    /** Whether to generate JSON Schema documents alongside interfaces. */
    Property<Boolean> getGenerateJsonSchema();

    /** Default Java package for generated interfaces. */
    Property<String> getDefaultPackage();

    /** Whether to generate setter methods alongside getters. */
    Property<Boolean> getGenerateSetters();
}
