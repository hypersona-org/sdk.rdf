package org.hypersona.sdk.rdf.generator.ontology;

import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;

import java.util.Optional;

/**
 * Common interface for hsd: resources that carry a name (hsd:name / rdfs:label).
 */
public interface HsdNamed {

    @Id
    String getId();

    @Predicate(HsdVocabulary.NAME)
    Optional<String> hsdName();

    @Predicate(HsdVocabulary.RDFS_LABEL)
    Optional<String> label();

    /**
     * Resolves the display name using fallback chain: hsd:name → rdfs:label → IRI fragment.
     */
    default String name() {
        return hsdName()
                .or(this::label)
                .orElseGet(() -> fallbackName(getId()));
    }

    private static String fallbackName(String iri) {
        if (iri == null) return "unknown";
        var hash = iri.lastIndexOf('#');
        if (hash >= 0 && hash < iri.length() - 1) return iri.substring(hash + 1);
        var slash = iri.lastIndexOf('/');
        if (slash >= 0 && slash < iri.length() - 1) return iri.substring(slash + 1);
        return iri;
    }
}
