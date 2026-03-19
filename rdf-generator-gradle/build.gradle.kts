plugins {
    `java-gradle-plugin`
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

dependencies {
    implementation(project(":rdf-generator"))

    testImplementation("org.junit.jupiter:junit-jupiter-engine:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
    testImplementation("org.assertj:assertj-core:3.27.7")
}

gradlePlugin {
    plugins {
        create("rdfGenerator") {
            id = "org.hypersona.sdk.rdf-generator"
            implementationClass = "org.hypersona.sdk.rdf.generator.gradle.RdfGeneratorPlugin"
        }
    }
}

tasks.test {
    useJUnitPlatform()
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
