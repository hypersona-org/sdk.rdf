plugins {
    `java-platform`
    `maven-publish`
}

javaPlatform {
    allowDependencies()
}

dependencies {
    constraints {
        api(project(":rdf"))
        api(project(":quarkus-rest"))
        api(project(":quarkus-rdf"))
        api(project(":rdf-generator-vocabulary"))
        api(project(":rdf-generator"))
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["javaPlatform"])
            artifactId = "rdf-bom"
        }
    }
}
