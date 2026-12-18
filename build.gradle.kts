plugins {
    id("org.sonarqube") version "7.6.0.18749"
}

version = file("version.txt").readText().trim()

sonar {
    properties {
        property("sonar.projectKey", "hypersona-org_sdk.rdf")
        property("sonar.organization", "hypersona-org")
    }
}

subprojects {
    version = rootProject.version

    repositories {
        mavenCentral()
    }

    pluginManager.withPlugin("java") {
        configure<JavaPluginExtension> {
            toolchain {
                languageVersion = JavaLanguageVersion.of(25)
            }
        }

        tasks.withType<Test> {
            useJUnitPlatform()
        }

        // Every jar carries the SDK's license (MPL-2.0) as META-INF/LICENSE.
        tasks.withType<Jar>().configureEach {
            from(rootProject.file("LICENSE")) {
                into("META-INF")
            }
        }
    }

    pluginManager.withPlugin("jacoco") {
        tasks.named<JacocoReport>("jacocoTestReport") {
            dependsOn(tasks.named("test"))
            reports {
                xml.required = true
            }
        }

        tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
            violationRules {
                rule {
                    limit {
                        minimum = "0.80".toBigDecimal()
                    }
                }
            }
        }

        tasks.named("test") {
            finalizedBy(tasks.named("jacocoTestReport"))
        }

        tasks.named("check") {
            dependsOn(tasks.named("jacocoTestCoverageVerification"))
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
            publications.withType<MavenPublication>().configureEach {
                pom {
                    url.set("https://github.com/hypersona-org/sdk.rdf")
                    licenses {
                        license {
                            name.set("Mozilla Public License 2.0")
                            url.set("https://www.mozilla.org/MPL/2.0/")
                            distribution.set("repo")
                        }
                    }
                    organization {
                        name.set("Thundr CommV")
                        url.set("https://thundr.be")
                    }
                    scm {
                        url.set("https://github.com/hypersona-org/sdk.rdf")
                        connection.set("scm:git:https://github.com/hypersona-org/sdk.rdf.git")
                    }
                }
            }
            repositories {
                maven {
                    name = "GitHubPackages"
                    url = uri("https://maven.pkg.github.com/hypersona-org/sdk.rdf")
                    credentials {
                        username = System.getenv("GITHUB_ACTOR")
                        password = System.getenv("GITHUB_TOKEN")
                    }
                }
            }
        }
    }
}
