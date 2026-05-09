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

    // Core rdf module — used at build time for RdfReader-based ontology parsing
    implementation(project(":rdf"))

    // Test dependencies
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
    testImplementation(libs.json.skema)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "rdf-generator"
        }
    }
}
