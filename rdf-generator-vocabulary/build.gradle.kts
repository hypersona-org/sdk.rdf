plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.assertj.core)

    testRuntimeOnly(libs.junit.platform.launcher)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "rdf-generator-vocabulary"
        }
    }
}

// HsdVocabulary holds compile-time String constants only: javac inlines them, so no bytecode exists to cover
// and this module runs no JaCoCo. Without the exclusion SonarCloud counts each new constant as an uncovered line.
sonar {
    properties {
        property("sonar.coverage.exclusions", "**/HsdVocabulary.java")
    }
}
