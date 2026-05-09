package org.hypersona.sdk.rdf.generator.ontology;

import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;

import java.net.URI;
import java.util.Optional;

/**
 * Common interface for hsd: resources that carry a name (hsd:name / rdfs:label).
 */
public interface HsdNamed {

    @Id
    URI getId();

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

    private static String fallbackName(URI uri) {
        if (uri == null) return "unknown";
        var s = uri.toString();
        var hash = s.lastIndexOf('#');
        if (hash >= 0 && hash < s.length() - 1) return s.substring(hash + 1);
        var slash = s.lastIndexOf('/');
        if (slash >= 0 && slash < s.length() - 1) return s.substring(slash + 1);
        return s;
    }
}
