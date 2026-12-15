plugins {
    `java-gradle-plugin`
    jacoco
    `maven-publish`
}

// Register functionalTest source set
val functionalTest by sourceSets.creating

dependencies {
    implementation(project(":rdf-generator"))

    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.junit.jupiter.params)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)

    "functionalTestImplementation"(libs.junit.jupiter.engine)
    "functionalTestImplementation"(libs.junit.jupiter.params)
    "functionalTestImplementation"(libs.assertj.core)
    "functionalTestRuntimeOnly"(libs.junit.platform.launcher)
}

gradlePlugin {
    plugins {
        create("rdfGenerator") {
            id = "org.hypersona.sdk.rdf-generator"
            implementationClass = "org.hypersona.sdk.rdf.generator.gradle.RdfGeneratorPlugin"
        }
    }
    testSourceSets(functionalTest)
}

val functionalTestTask = tasks.register<Test>("functionalTest") {
    group = "verification"
    description = "Runs the plugin functional tests with Gradle TestKit."
    testClassesDirs = functionalTest.output.classesDirs
    classpath = functionalTest.runtimeClasspath
    useJUnitPlatform()

    // Pass the JaCoCo agent JVM arg so that the Gradle builds spawned by
    // GradleRunner record coverage for the plugin classes under test.
    val jacocoAgent = zipTree(configurations["jacocoAgent"].singleFile)
            .filter { it.name == "jacocoagent.jar" }.singleFile
    val execFile = layout.buildDirectory.file("jacoco/functionalTest.exec")
    jvmArgs(
        "-Dorg.gradle.jvmargs=" +
        "-javaagent:${jacocoAgent}=destfile=${execFile.get().asFile.absolutePath},append=true"
    )
}

tasks.check {
    dependsOn(functionalTestTask)
}

tasks.jacocoTestReport {
    dependsOn(functionalTestTask)
    // Merge both test and functionalTest execution data
    executionData.setFrom(fileTree(layout.buildDirectory.dir("jacoco")) {
        include("*.exec")
    })
}

// The plugin is mostly covered by the functional tests, so the coverage rule
// reads the same merged execution data as the report.
tasks.jacocoTestCoverageVerification {
    dependsOn(functionalTestTask)
    executionData.setFrom(fileTree(layout.buildDirectory.dir("jacoco")) {
        include("*.exec")
    })
}

publishing {
    publications {
        // gradlePlugin auto-creates publications; add repository config
    }
}
