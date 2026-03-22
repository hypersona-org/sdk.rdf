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
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)

    "functionalTestImplementation"(libs.junit.jupiter.engine)
    "functionalTestImplementation"(libs.junit.jupiter.params)
    "functionalTestRuntimeOnly"(libs.junit.platform.launcher)
    "functionalTestImplementation"(libs.assertj.core)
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

publishing {
    publications {
        // gradlePlugin auto-creates publications; add repository config
    }
}
