package org.hypersona.sdk.rdf.generator.ontology;

import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;

import java.util.List;
import java.util.Optional;

/**
 * Proxy interface for reading {@code hsd:Property} resources from an ontology model.
 */
@Rdf
@Type(HsdVocabulary.PROPERTY_CLASS)
public interface HsdPropertyDef extends HsdNamed {

    @Predicate(HsdVocabulary.PATH)
    Optional<String> pathIri();

    @Predicate(HsdVocabulary.DATATYPE)
    Optional<String> datatype();

    @Predicate(HsdVocabulary.NODE_SHAPE)
    Optional<String> nodeShapeRef();

    @Predicate(HsdVocabulary.ENUMERATION_REF)
    Optional<String> enumerationRef();

    @Predicate(HsdVocabulary.URI)
    Optional<String> uri();

    /** The classes a resource this link points to may have ({@code hsd:class}); empty when it does not say. */
    @Predicate(HsdVocabulary.LINK_CLASS)
    List<String> linkClasses();

    @Predicate(HsdVocabulary.ANY_VALUE)
    Optional<String> anyValue();

    @Predicate(HsdVocabulary.ONE_OF)
    List<String> oneOfRefs();

    @Predicate(HsdVocabulary.MIN_COUNT)
    Optional<Integer> minCount();

    @Predicate(HsdVocabulary.MAX_COUNT)
    Optional<Integer> maxCount();

    default boolean isRequired() {
        return minCount().orElse(0) >= 1;
    }

    default boolean isMultiValued() {
        return maxCount().map(max -> max != 1).orElse(true);
    }

    default boolean isLiteral() {
        return datatype().isPresent();
    }

    default boolean isNestedShape() {
        return nodeShapeRef().isPresent();
    }

    default boolean isEnumeration() {
        return enumerationRef().isPresent();
    }

    default boolean isUri() {
        return Boolean.parseBoolean(uri().orElse("false"));
    }

    /** True when the property takes any RDF value: an IRI or a literal of any datatype. */
    default boolean isAnyValue() {
        return Boolean.parseBoolean(anyValue().orElse("false"));
    }

    default boolean isUnion() {
        return !oneOfRefs().isEmpty();
    }
}
