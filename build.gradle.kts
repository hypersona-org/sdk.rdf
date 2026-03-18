plugins {
    id("org.sonarqube") version "7.2.3.7755"
}

version = file("version.txt").readText().trim()

sonar {
    properties {
        property("sonar.projectKey", "thundr-be_sdk.rdf")
        property("sonar.organization", "thundr")
        property(
            "sonar.coverage.jacoco.xmlReportPaths",
            "${project(":rdf").layout.buildDirectory.get()}/reports/jacoco/test/jacocoTestReport.xml"
        )
    }
}
