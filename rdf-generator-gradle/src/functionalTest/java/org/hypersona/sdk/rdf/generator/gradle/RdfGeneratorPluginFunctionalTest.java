package org.hypersona.sdk.rdf.generator.gradle;

import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class RdfGeneratorPluginFunctionalTest {

    @TempDir
    Path projectDir;

    @BeforeEach
    void setUp() throws IOException {
        Files.writeString(projectDir.resolve("settings.gradle"), "");
    }

    @Test
    void generatesInterfacesFromOntology() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        var result = runner("generateRdfInterfaces").build();

        assertThat(result.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(result.getOutput()).contains("generated 2 interface(s) and 1 enumeration(s)");

        var outputDir = projectDir.resolve("build/generated/sources/rdf");
        assertThat(outputDir.resolve("com/example/domain/Person.java")).exists();
        assertThat(outputDir.resolve("com/example/domain/Address.java")).exists();
    }

    @Test
    void runsUnderTheConfigurationCache() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        var stored = runner("generateRdfInterfaces", "--configuration-cache").build();
        assertThat(stored.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(stored.getOutput()).contains("Configuration cache entry stored");

        var person = projectDir.resolve("build/generated/sources/rdf/com/example/domain/Person.java");
        Files.delete(person);
        var reused = runner("generateRdfInterfaces", "--configuration-cache").build();
        assertThat(reused.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(reused.getOutput()).contains("Reusing configuration cache");
        assertThat(person).exists();
    }

    @Test
    void generatesJsonLdContextsByDefault() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        runner("generateRdfInterfaces").build();

        var contextDir = projectDir.resolve("build/generated/resources/rdf");
        assertThat(contextDir.resolve("Person.context.jsonld")).exists();
        assertThat(contextDir.resolve("Address.context.jsonld")).exists();
    }

    @Test
    void skipsJsonLdContextsWhenDisabled() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                    generateJsonLdContext = false
                }
                """);

        runner("generateRdfInterfaces").build();

        var contextDir = projectDir.resolve("build/generated/resources/rdf");
        // Context dir may exist but should contain no .jsonld files
        if (Files.exists(contextDir)) {
            try (var walk = Files.walk(contextDir)) {
                assertThat(walk.filter(p -> p.toString().endsWith(".jsonld")).count()).isZero();
            }
        }
    }

    @Test
    void generatedInterfaceContainsExpectedAnnotations() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        runner("generateRdfInterfaces").build();

        var personJava = Files.readString(
                projectDir.resolve("build/generated/sources/rdf/com/example/domain/Person.java"));
        assertThat(personJava).contains("@Rdf");
        assertThat(personJava).contains("@Type(\"https://example.org/ontology#Person\")");
        assertThat(personJava).contains("@JsonLdContext(\"https://example.org/contexts/person.jsonld\")");
        assertThat(personJava).contains("@Predicate(\"https://example.org/ontology#name\")");
        assertThat(personJava).contains("String name()");
        assertThat(personJava).contains("void validate()");
    }

    @Test
    void usesCustomSourceDirectory() throws IOException {
        var customDir = projectDir.resolve("custom/ontology");
        Files.createDirectories(customDir);
        Files.writeString(customDir.resolve("shapes.ttl"), minimalOntology());

        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    sourceDir = file('custom/ontology')
                    defaultPackage = 'my.pkg'
                }
                """);

        var result = runner("generateRdfInterfaces").build();

        assertThat(result.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(projectDir.resolve("build/generated/sources/rdf/my/pkg/Thing.java")).exists();
    }

    @Test
    void taskIsUpToDateOnSecondRun() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        runner("generateRdfInterfaces").build();
        var result = runner("generateRdfInterfaces").build();

        assertThat(result.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.UP_TO_DATE);
    }

    @Test
    void compileJavaDependsOnGenerate() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        var result = runner("compileJava", "--dry-run").build();

        assertThat(result.getOutput()).contains(":generateRdfInterfaces");
    }

    @Test
    void worksWithoutJavaPlugin() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        var result = runner("generateRdfInterfaces").build();

        assertThat(result.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(projectDir.resolve("build/generated/sources/rdf/com/example/domain/Person.java")).exists();
    }

    @Test
    void aShapeRemovedFromTheOntologyLeavesNoGeneratedFile() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);
        runner("generateRdfInterfaces").build();
        var sources = projectDir.resolve("build/generated/sources/rdf/com/example/domain");
        var contexts = projectDir.resolve("build/generated/resources/rdf");
        assertThat(sources.resolve("Address.java")).exists();

        var ontology = projectDir.resolve("src/main/ontology/shapes.ttl");
        Files.writeString(ontology, Files.readString(ontology).replace("ex:AddressShape", "ex:GoneShape")
                .replace("rdfs:label \"Address\"", "rdfs:label \"Place\""));
        runner("generateRdfInterfaces").build();

        assertThat(sources.resolve("Address.java")).doesNotExist();
        assertThat(contexts.resolve("Address.context.jsonld")).doesNotExist();
        assertThat(sources.resolve("Place.java")).exists();
        assertThat(sources.resolve("Person.java")).exists();
    }

    @Test
    void contextsWrittenToOutputDirWhenContextDirUnset() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                tasks.named('generateRdfInterfaces') {
                    contextDir.set(provider { null })
                }
                """);

        runner("generateRdfInterfaces").build();

        // Contexts should fall back to outputDir
        var outputDir = projectDir.resolve("build/generated/sources/rdf");
        assertThat(outputDir.resolve("Person.context.jsonld")).exists();
        assertThat(outputDir.resolve("Address.context.jsonld")).exists();
    }

    @Test
    void generateSettersFlagProducesSetterMethods() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                    generateSetters = true
                }
                """);

        var result = runner("generateRdfInterfaces").build();

        assertThat(result.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);

        var personJava = Files.readString(
                projectDir.resolve("build/generated/sources/rdf/com/example/domain/Person.java"));
        assertThat(personJava).contains("void setName(String name)");
        assertThat(personJava).contains("void setAge(Integer age)");
    }

    @Test
    void generateSettersFalseByDefaultProducesNoSetters() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        runner("generateRdfInterfaces").build();

        var personJava = Files.readString(
                projectDir.resolve("build/generated/sources/rdf/com/example/domain/Person.java"));
        assertThat(personJava).doesNotContain("void set");
    }

    @Test
    void generateJsonSchemaProducesSchemaPerShapeAndEnum() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                    generateJsonSchema = true
                }
                """);

        var result = runner("generateRdfInterfaces").build();

        assertThat(result.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);

        var schemaDir = projectDir.resolve("build/generated/resources/jsonschema");
        assertThat(schemaDir.resolve("Person.schema.json")).exists();
        assertThat(schemaDir.resolve("Address.schema.json")).exists();
        assertThat(schemaDir.resolve("Status.schema.json")).exists();

        var personSchema = Files.readString(schemaDir.resolve("Person.schema.json"));
        assertThat(personSchema)
                .contains("\"$schema\" : \"https://json-schema.org/draft/2020-12/schema\"")
                .contains("\"title\" : \"Person\"")
                .contains("\"@type\"")
                .contains("\"const\" : \"Person\"");
    }

    @Test
    void generateJsonSchemaDisabledByDefaultProducesNoFiles() throws IOException {
        writeOntology();
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    defaultPackage = 'com.example.domain'
                }
                """);

        runner("generateRdfInterfaces").build();

        var schemaDir = projectDir.resolve("build/generated/resources/jsonschema");
        if (Files.exists(schemaDir)) {
            try (var walk = Files.walk(schemaDir)) {
                assertThat(walk.filter(p -> p.toString().endsWith(".schema.json")).count()).isZero();
            }
        }
    }

    @Test
    void failsGracefullyWhenSourceDirMissing() throws IOException {
        writeBuildFile("""
                plugins {
                    id 'java'
                    id 'org.hypersona.sdk.rdf-generator'
                }
                rdfGenerator {
                    sourceDir = file('nonexistent')
                    defaultPackage = 'com.example.domain'
                }
                """);

        var result = runner("generateRdfInterfaces").buildAndFail();

        assertThat(result.task(":generateRdfInterfaces").getOutcome()).isEqualTo(TaskOutcome.FAILED);
    }

    private GradleRunner runner(String... args) {
        return GradleRunner.create()
                .withProjectDir(projectDir.toFile())
                .withArguments(args)
                .withPluginClasspath()
                .forwardOutput();
    }

    private void writeBuildFile(String content) throws IOException {
        Files.writeString(projectDir.resolve("build.gradle"), content);
    }

    private void writeOntology() throws IOException {
        var ontologyDir = projectDir.resolve("src/main/ontology");
        Files.createDirectories(ontologyDir);
        Files.writeString(ontologyDir.resolve("shapes.ttl"), sampleOntology());
    }

    private String minimalOntology() {
        return """
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
                @prefix ex:   <https://example.org/ontology#> .

                ex:ThingShape
                    a hsd:Shape ;
                    rdfs:label "Thing" ;
                    hsd:targetClass ex:Thing ;
                    hsd:property ex:ThingShape_label .

                ex:ThingShape_label
                    a hsd:Property ;
                    rdfs:label "label" ;
                    hsd:path ex:label ;
                    hsd:datatype xsd:string ;
                    hsd:minCount 1 .
                """;
    }

    private String sampleOntology() {
        return """
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
                @prefix ex:   <https://example.org/ontology#> .

                ex:StatusEnum
                    a hsd:Enumeration ;
                    rdfs:label "Status" ;
                    hsd:member ex:Active, ex:Inactive, ex:Pending .

                ex:Active   rdfs:label "active" .
                ex:Inactive rdfs:label "inactive" .
                ex:Pending  rdfs:label "pending" .

                ex:PersonShape
                    a hsd:Shape ;
                    rdfs:label "Person" ;
                    hsd:targetClass ex:Person ;
                    hsd:jsonLdContext <https://example.org/contexts/person.jsonld> ;
                    hsd:property ex:PersonShape_name, ex:PersonShape_age .

                ex:PersonShape_name
                    a hsd:Property ;
                    rdfs:label "name" ;
                    hsd:path ex:name ;
                    hsd:datatype xsd:string ;
                    hsd:minCount 1 ;
                    hsd:maxCount 1 .

                ex:PersonShape_age
                    a hsd:Property ;
                    rdfs:label "age" ;
                    hsd:path ex:age ;
                    hsd:datatype xsd:integer ;
                    hsd:minCount 0 ;
                    hsd:maxCount 1 .

                ex:AddressShape
                    a hsd:Shape ;
                    rdfs:label "Address" ;
                    hsd:targetClass ex:Address ;
                    hsd:property ex:AddressShape_street .

                ex:AddressShape_street
                    a hsd:Property ;
                    rdfs:label "street" ;
                    hsd:path ex:street ;
                    hsd:datatype xsd:string ;
                    hsd:minCount 1 .
                """;
    }
}
