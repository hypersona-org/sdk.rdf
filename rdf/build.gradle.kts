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

tasks.test {
    providers.environmentVariable("TEST_MAX_HEAP").orNull?.let { maxHeapSize = it }
}
