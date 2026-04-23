plugins {
    java
    jacoco
    `maven-publish`
    id("org.kordamp.gradle.jandex") version "2.3.0"
}

dependencies {
    implementation(project(":rdf"))
    testImplementation(testFixtures(project(":rdf")))

    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    // Quarkus REST (RESTEasy Reactive)
    compileOnly(libs.quarkus.rest)

    // RDF4J Rio parsers/writers for additional formats (Turtle comes transitively from :rdf)
    implementation(libs.rdf4j.rio.nquads) {
        exclude(group = "com.fasterxml.jackson.core")
    }
    implementation(libs.rdf4j.rio.rdfxml) {
        exclude(group = "com.fasterxml.jackson.core")
    }

    // Test dependencies
    testImplementation(libs.quarkus.rest)
    testImplementation(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.assertj.core)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "rdf-quarkus-rest"
        }
    }
}
