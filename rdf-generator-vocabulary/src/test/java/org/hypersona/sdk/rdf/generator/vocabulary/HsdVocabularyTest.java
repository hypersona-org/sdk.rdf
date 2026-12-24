package org.hypersona.sdk.rdf.generator.vocabulary;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HsdVocabularyTest {

    // ── Package class ─────────────────────────────────────────────────────

    @Test
    void packageConstantShouldEqualNamespacePlusPackage() {
        // given / when
        var value = HsdVocabulary.PACKAGE;

        // then
        assertThat(value)
                .isEqualTo(HsdVocabulary.NAMESPACE + "Package")
                .isEqualTo("https://hypersona.org/sdk/domain#Package");
    }

    // ── Package properties ────────────────────────────────────────────────

    @Test
    void slugConstantShouldEqualNamespacePlusSlug() {
        // given / when
        var value = HsdVocabulary.SLUG;

        // then
        assertThat(value)
                .isEqualTo(HsdVocabulary.NAMESPACE + "slug")
                .isEqualTo("https://hypersona.org/sdk/domain#slug");
    }

    @Test
    void packageVersionConstantShouldEqualNamespacePlusPackageVersion() {
        // given / when
        var value = HsdVocabulary.PACKAGE_VERSION;

        // then
        assertThat(value)
                .isEqualTo(HsdVocabulary.NAMESPACE + "packageVersion")
                .isEqualTo("https://hypersona.org/sdk/domain#packageVersion");
    }

    @Test
    void containsConstantShouldEqualNamespacePlusContains() {
        // given / when
        var value = HsdVocabulary.CONTAINS;

        // then
        assertThat(value)
                .isEqualTo(HsdVocabulary.NAMESPACE + "contains")
                .isEqualTo("https://hypersona.org/sdk/domain#contains");
    }

    @Test
    void dependsOnConstantShouldEqualNamespacePlusDependsOn() {
        // given / when
        var value = HsdVocabulary.DEPENDS_ON;

        // then
        assertThat(value)
                .isEqualTo(HsdVocabulary.NAMESPACE + "dependsOn")
                .isEqualTo("https://hypersona.org/sdk/domain#dependsOn");
    }

    @Test
    void packageOwnerConstantShouldEqualNamespacePlusPackageOwner() {
        // given / when
        var value = HsdVocabulary.PACKAGE_OWNER;

        // then
        assertThat(value)
                .isEqualTo(HsdVocabulary.NAMESPACE + "packageOwner")
                .isEqualTo("https://hypersona.org/sdk/domain#packageOwner");
    }

    // ── Icon ──────────────────────────────────────────────────────────────

    @Test
    void iconConstantShouldEqualNamespacePlusIcon() {
        // given / when
        var value = HsdVocabulary.ICON;

        // then
        assertThat(value)
                .isEqualTo(HsdVocabulary.NAMESPACE + "icon")
                .isEqualTo("https://hypersona.org/sdk/domain#icon");
    }

    @Test
    void vocabularyDocumentShouldDeclareIconWithoutDomain() throws Exception {
        // given
        String turtle;
        try (var in = HsdVocabulary.class.getResourceAsStream("/vocabulary.ttl")) {
            turtle = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }

        // when
        int start = turtle.indexOf("hsd:icon\n");
        String declaration = turtle.substring(start, turtle.indexOf(" .\n", start));

        // then
        assertThat(start).isNotNegative();
        assertThat(declaration).contains("a rdf:Property", "rdfs:range xsd:string").doesNotContain("rdfs:domain");
    }

    // ── Any value ─────────────────────────────────────────────────────────

    @Test
    void anyValueConstantIsDeclaredInTheVocabularyDocument() throws Exception {
        String turtle;
        try (var in = HsdVocabulary.class.getResourceAsStream("/vocabulary.ttl")) {
            turtle = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }

        int start = turtle.indexOf("hsd:anyValue\n");
        String declaration = turtle.substring(start, turtle.indexOf(" .\n", start));

        assertThat(HsdVocabulary.ANY_VALUE).isEqualTo("https://hypersona.org/sdk/domain#anyValue");
        assertThat(start).isNotNegative();
        assertThat(declaration).contains("a rdf:Property", "rdfs:domain hsd:Property", "rdfs:range xsd:boolean");
    }

    // ── Minimum length and search ─────────────────────────────────────────

    @Test
    void minLengthConstantIsDeclaredInTheVocabularyDocument() throws Exception {
        assertThat(HsdVocabulary.MIN_LENGTH).isEqualTo("https://hypersona.org/sdk/domain#minLength");
        assertThat(declaration("hsd:minLength"))
                .contains("a rdf:Property", "rdfs:domain hsd:Property", "rdfs:range xsd:nonNegativeInteger");
    }

    @Test
    void searchableConstantIsDeclaredInTheVocabularyDocument() throws Exception {
        assertThat(HsdVocabulary.SEARCHABLE).isEqualTo("https://hypersona.org/sdk/domain#searchable");
        assertThat(declaration("hsd:searchable"))
                .contains("a rdf:Property", "rdfs:domain hsd:Property", "rdfs:range xsd:string");
    }

    private static String declaration(String term) throws java.io.IOException {
        try (var in = HsdVocabulary.class.getResourceAsStream("/vocabulary.ttl")) {
            var turtle = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            int start = turtle.indexOf(term + "\n");
            assertThat(start).isNotNegative();
            return turtle.substring(start, turtle.indexOf(" .\n", start));
        }
    }

    // ── XSD anyURI ────────────────────────────────────────────────────────

    @Test
    void xsdAnyUriConstantShouldEqualXsdNamespacePlusAnyUri() {
        // given / when
        var value = HsdVocabulary.XSD_ANY_URI;

        // then
        assertThat(value)
                .isEqualTo(HsdVocabulary.XSD_NAMESPACE + "anyURI")
                .isEqualTo("http://www.w3.org/2001/XMLSchema#anyURI");
    }
}
