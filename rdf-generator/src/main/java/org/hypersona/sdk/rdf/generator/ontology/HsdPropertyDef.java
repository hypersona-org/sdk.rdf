package org.hypersona.sdk.rdf.generator.ontology;

import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;

import java.util.List;
import java.util.Optional;
import java.util.Set;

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

    /** The {@code hsd:minLength} values as written. Use {@link #minLength()} for the minimum. */
    @Predicate(HsdVocabulary.MIN_LENGTH)
    List<String> minLengthValues();

    /** The {@code hsd:searchable} values as written. Use {@link #searchable()} for the use. */
    @Predicate(HsdVocabulary.SEARCHABLE)
    List<String> searchableValues();

    /**
     * The fewest characters (Unicode code points) a literal of this property has, as the property itself says. Empty
     * when it says nothing or anything but one non-negative integer. {@link MinLengths} adds what a shape inherits.
     */
    default Optional<Integer> minLength() {
        var values = minLengthValues();
        if (values.size() != 1 || !values.getFirst().matches("\\d+")) {
            return Optional.empty();
        }
        try {
            return Optional.of(Integer.parseInt(values.getFirst()));
        } catch (NumberFormatException _) {
            return Optional.empty();
        }
    }

    /** How this property is searched. Empty when it has no mark, or one that cannot work ({@link #searchableProblem}). */
    default Optional<SearchUse> searchable() {
        var marks = searchableValues();
        return marks.isEmpty() || searchableProblem().isPresent() ? Optional.empty() : SearchUse.of(marks.getFirst());
    }

    /** Why the {@code hsd:searchable} mark cannot work, as the end of a sentence. Empty without a mark. */
    default Optional<String> searchableProblem() {
        var marks = searchableValues();
        if (marks.isEmpty()) {
            return Optional.empty();
        }
        if (marks.size() > 1) {
            return Optional.of("more than once");
        }
        var use = SearchUse.of(marks.getFirst());
        if (use.isEmpty()) {
            return Optional.of("which is \"value\" or \"text\"");
        }
        if (pathIri().isEmpty()) {
            return Optional.of("but it has no hsd:path");
        }
        if (isUnion() || isNestedShape() || isAnyValue()
                || datatype().filter(HsdVocabulary.RDF_JSON::equals).isPresent()) {
            return Optional.of("but only a property with plain values, links or a choice list can be searched");
        }
        var text = !isEnumeration() && !isUri() && datatype()
                .filter(Set.of(HsdVocabulary.XSD_STRING, HsdVocabulary.RDF_LANG_STRING)::contains).isPresent();
        return use.get() == SearchUse.TEXT && !text ? Optional.of("as \"text\", but its values are not text")
                : Optional.empty();
    }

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

    /** True unless every value is a node: a link, a member of an enumeration, a nested shape or a union. */
    default boolean takesLiterals() {
        return isAnyValue() || !(isUnion() || isUri() || isEnumeration() || isNestedShape());
    }
}
