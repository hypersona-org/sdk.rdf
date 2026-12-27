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
    implementation(libs.titanium.jcs)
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
    testRuntimeOnly(libs.rdf4j.rio.trig)
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly(libs.slf4j.simple)
}

// What the SDK did on Titanium JSON-LD 1.7.0, for the tests that hold today's SDK against it: documents people stored
// were written by it. Titanium 1.7 and 2 share their package names, so the tests load it in a class loader of its own.
// The version is part of the test, so it is not in the version catalog, where Dependabot would raise it.
val titanium17: SourceSet = sourceSets.create("titanium17")
dependencies {
    "titanium17Implementation"("com.apicatalog:titanium-json-ld") {
        version { strictly("1.7.0") }
    }
    "titanium17Implementation"(libs.jakarta.json.api)
    "titanium17RuntimeOnly"(libs.parsson)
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

    val titanium17Classpath = titanium17.runtimeClasspath
    inputs.files(titanium17Classpath).withNormalizer(ClasspathNormalizer::class)
    jvmArgumentProviders.add(CommandLineArgumentProvider { listOf("-Dtitanium17.classpath=${titanium17Classpath.asPath}") })
}
