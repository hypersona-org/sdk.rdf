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
}
