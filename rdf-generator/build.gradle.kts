plugins {
    `java-library`
    jacoco
    `maven-publish`
}

dependencies {
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    api(project(":rdf-generator-vocabulary"))

    // RDF4J Rio parsers for reading ontology files
    implementation(libs.rdf4j.rio.turtle) {
        exclude(group = "com.fasterxml.jackson.core")
        exclude(group = "org.assertj")
    }
    implementation(libs.rdf4j.rio.nquads) {
        exclude(group = "com.fasterxml.jackson.core")
    }

    // JavaPoet for type-safe Java source generation
    implementation(libs.javapoet)

    // Core rdf module: ontology parsing, and the Model, IRI, JsonObject and ValidationResult
    // types that the runtime artefact and ShapeValidator signatures expose
    api(project(":rdf"))

    // Test dependencies
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
    testImplementation(libs.json.skema)
}

// Quarkus 3.40 apps enforce jackson-annotations 2.21, older than the 2.22 that Jackson 3.2 asks for.
val jacksonAnnotationsFloor: Configuration by configurations.creating {
    isTransitive = false
}

dependencies {
    jacksonAnnotationsFloor("com.fasterxml.jackson.core:jackson-annotations:2.21")
}

val jacksonAnnotationsFloorTest = tasks.register<Test>("jacksonAnnotationsFloorTest") {
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
            .filter { !it.name.startsWith("jackson-annotations-") } + jacksonAnnotationsFloor
    systemProperty("jackson.annotations.floor", "true")
    filter {
        includeTestsMatching("*JacksonAnnotationsFloorTest")
    }
}

tasks.test {
    dependsOn(jacksonAnnotationsFloorTest)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "rdf-generator"
        }
    }
}
