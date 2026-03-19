package org.hypersona.sdk.rdf.generator.ontology;

import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Type;

import java.util.List;

/**
 * Proxy interface for reading {@code hsd:Enumeration} resources from an ontology model.
 */
@Rdf
@Type(HsdVocabulary.ENUMERATION)
public interface HsdEnumeration extends HsdNamed {

    @Predicate(HsdVocabulary.MEMBER)
    List<HsdMember> members();
}
