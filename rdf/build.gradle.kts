plugins {
    `java-library`
    `java-test-fixtures`
    jacoco
    `maven-publish`
}

dependencies {
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    api(libs.jackson.databind)
    api(libs.jackson.core)
    api(libs.titanium.jsonld)
    api(libs.titanium.rdf.primitives)
    api(libs.jakarta.json.api)
    api(libs.rdf4j.rio.turtle) {
        exclude(group = "com.fasterxml.jackson.core", module = "jackson-core")
        exclude(group = "com.fasterxml.jackson.core", module = "jackson-databind")
        exclude(group = "org.assertj", module = "assertj-core")
    }
    implementation(libs.parsson)

    testFixturesImplementation(libs.assertj.core)

    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.junit.jupiter.params)
    testImplementation(libs.hamcrest)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly(libs.slf4j.simple)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "rdf"
        }
    }
}

// The test JVM runs every rdf test class, and the LargeDocuments cases keep a
// wall-clock bound. With Gradle's 512 MiB default the heap fills up by the time
// they run and GC triples their time (LIST: 2 s alone, 6 s in the full run, over
// 10 s on a GitHub-hosted runner), so give the test JVM 2 GiB unless overridden.
tasks.test {
    maxHeapSize = providers.environmentVariable("TEST_MAX_HEAP").orNull?.takeIf { it.isNotBlank() } ?: "2g"
}
