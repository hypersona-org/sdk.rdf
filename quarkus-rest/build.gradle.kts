plugins {
    java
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

val quarkusVersion = "3.34.0"
val rdf4jVersion = "5.3.0-M2"

dependencies {
    implementation(project(":rdf"))
    testImplementation(testFixtures(project(":rdf")))

    compileOnly("org.projectlombok:lombok:1.18.44")
    annotationProcessor("org.projectlombok:lombok:1.18.44")
    testCompileOnly("org.projectlombok:lombok:1.18.44")
    testAnnotationProcessor("org.projectlombok:lombok:1.18.44")

    // Quarkus REST (RESTEasy Reactive)
    compileOnly("io.quarkus:quarkus-rest:$quarkusVersion")

    // RDF4J Rio parsers/writers for additional formats (Turtle comes transitively from :rdf)
    implementation("org.eclipse.rdf4j:rdf4j-rio-nquads:$rdf4jVersion") {
        exclude(group = "com.fasterxml.jackson.core")
    }
    implementation("org.eclipse.rdf4j:rdf4j-rio-rdfxml:$rdf4jVersion") {
        exclude(group = "com.fasterxml.jackson.core")
    }

    // Test dependencies
    testImplementation("io.quarkus:quarkus-rest:$quarkusVersion")
    testImplementation("org.junit.jupiter:junit-jupiter-engine:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
    testImplementation("org.mockito:mockito-core:5.12.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.12.0")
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
            artifactId = "rdf-quarkus-rest"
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
