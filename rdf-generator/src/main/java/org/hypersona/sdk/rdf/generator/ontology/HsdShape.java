package org.hypersona.sdk.rdf.generator.ontology;

import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;

import java.util.List;
import java.util.Optional;

/**
 * Proxy interface for reading {@code hsd:Shape} resources from an ontology model.
 */
@Rdf
@Type(HsdVocabulary.SHAPE)
public interface HsdShape extends HsdNamed {

    @Predicate(HsdVocabulary.TARGET_CLASS)
    Optional<String> targetClass();

    @Predicate(HsdVocabulary.JSON_LD_CONTEXT)
    List<String> jsonLdContexts();

    @Predicate(HsdVocabulary.EXTENDS)
    Optional<String> extendsShape();

    @Predicate(HsdVocabulary.PROPERTY)
    List<HsdPropertyDef> properties();

    /**
     * The name of the shape's icon ({@code hsd:icon}), if it gives one. Parse model only: the generators do not
     * project it. An application that shows icons usually falls back to the package's icon.
     */
    @Predicate(HsdVocabulary.ICON)
    Optional<String> icon();
}
