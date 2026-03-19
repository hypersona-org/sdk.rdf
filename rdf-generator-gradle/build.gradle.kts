plugins {
    `java-gradle-plugin`
    jacoco
    `maven-publish`
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

// Register functionalTest source set
val functionalTest by sourceSets.creating

dependencies {
    implementation(project(":rdf-generator"))

    testImplementation("org.junit.jupiter:junit-jupiter-engine:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
    testImplementation("org.assertj:assertj-core:3.27.7")

    "functionalTestImplementation"(platform("org.junit:junit-bom:5.10.2"))
    "functionalTestImplementation"("org.junit.jupiter:junit-jupiter")
    "functionalTestRuntimeOnly"("org.junit.platform:junit-platform-launcher:1.10.2")
    "functionalTestImplementation"("org.assertj:assertj-core:3.27.7")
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

tasks.test {
    useJUnitPlatform()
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
    reports {
        xml.required = true
    }
}

publishing {
    publications {
        // gradlePlugin auto-creates publications; add repository config
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/thundr-be/sdk.rdf")
            credentials {
                username = System.getenv("GITHUB_ACTOR")
                password = System.getenv("GITHUB_TOKEN")
            }
        }
    }
}
