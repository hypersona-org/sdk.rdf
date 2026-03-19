plugins {
    `java-library`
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

val rdf4jVersion = "5.3.0-M2"

dependencies {
    api(project(":rdf-generator-vocabulary"))

    // RDF4J Rio parsers for reading ontology files
    implementation("org.eclipse.rdf4j:rdf4j-rio-turtle:$rdf4jVersion") {
        exclude(group = "com.fasterxml.jackson.core")
        exclude(group = "org.assertj")
    }
    implementation("org.eclipse.rdf4j:rdf4j-rio-nquads:$rdf4jVersion") {
        exclude(group = "com.fasterxml.jackson.core")
    }

    // JavaPoet for type-safe Java source generation
    implementation("com.squareup:javapoet:1.13.0")

    // Annotations from the core rdf module (compile-only — not a runtime dependency)
    compileOnly(project(":rdf"))

    // Test dependencies
    testImplementation(project(":rdf"))
    testImplementation("org.junit.jupiter:junit-jupiter-engine:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
    testImplementation("org.assertj:assertj-core:3.27.7")
}

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required = true
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "rdf-generator"
        }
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
