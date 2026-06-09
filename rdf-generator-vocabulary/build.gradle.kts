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
