plugins {
    java
    jacoco
    `maven-publish`
}

dependencies {
    implementation(project(":rdf"))
    implementation(project(":quarkus-rest"))

    compileOnly(libs.lombok)
    // Quarkus REST brings Arc CDI transitively — use compileOnly to avoid bundling at runtime
    compileOnly(libs.quarkus.rest)
    annotationProcessor(libs.lombok)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    testImplementation(libs.quarkus.rest)
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "rdf-quarkus"
        }
    }
}
