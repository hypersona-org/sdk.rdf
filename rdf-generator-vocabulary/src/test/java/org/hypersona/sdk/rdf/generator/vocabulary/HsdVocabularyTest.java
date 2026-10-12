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
