plugins {
    java
    jacoco
    `maven-publish`
}

dependencies {
    implementation(project(":rdf"))
    implementation(project(":quarkus-rest"))

    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    // Quarkus REST brings Arc CDI transitively — use compileOnly to avoid bundling at runtime
    compileOnly(libs.quarkus.rest)

    testImplementation(libs.quarkus.rest)
    testImplementation(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "rdf-quarkus"
        }
    }
}
