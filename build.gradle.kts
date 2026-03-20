plugins {
    id("org.sonarqube") version "7.2.3.7755"
}

version = file("version.txt").readText().trim()

sonar {
    properties {
        property("sonar.projectKey", "thundr-be_sdk.rdf")
        property("sonar.organization", "thundr")
    }
}

subprojects {
    repositories {
        mavenCentral()
    }

    pluginManager.withPlugin("java") {
        configure<JavaPluginExtension> {
            toolchain {
                languageVersion = JavaLanguageVersion.of(21)
            }
        }

        tasks.withType<Test> {
            useJUnitPlatform()
        }
    }

    pluginManager.withPlugin("jacoco") {
        tasks.named<JacocoReport>("jacocoTestReport") {
            dependsOn(tasks.named("test"))
            reports {
                xml.required = true
            }
        }

        tasks.named("test") {
            finalizedBy(tasks.named("jacocoTestReport"))
        }

        sonar {
            properties {
                property(
                    "sonar.coverage.jacoco.xmlReportPaths",
                    "${layout.buildDirectory.get()}/reports/jacoco/test/jacocoTestReport.xml"
                )
            }
        }
    }

    pluginManager.withPlugin("maven-publish") {
        configure<PublishingExtension> {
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
    }
}
