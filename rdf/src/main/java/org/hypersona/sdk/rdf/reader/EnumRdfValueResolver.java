package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hypersona.sdk.rdf.reader.annotations.RdfEnum;
import org.hypersona.sdk.rdf.reader.annotations.RdfValue;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Resolves the mapping between Java enum constants and RDF IRIs.
 * Supports both {@link RdfEnum} (class-level base namespace) and
 * {@link RdfValue} (per-constant IRI override) annotations.
 */
class EnumRdfValueResolver {

    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();
    private static final ConcurrentHashMap<Class<?>, Map<String, Enum<?>>> IRI_TO_ENUM_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Class<?>, Map<Enum<?>, String>> ENUM_TO_IRI_CACHE = new ConcurrentHashMap<>();

    static boolean isRdfEnum(Class<?> type) {
        if (!type.isEnum()) {
            return false;
        }
        if (type.isAnnotationPresent(RdfEnum.class)) {
            return true;
        }
        for (var constant : type.getEnumConstants()) {
            try {
                if (type.getField(((Enum<?>) constant).name()).isAnnotationPresent(RdfValue.class)) {
                    return true;
                }
            } catch (NoSuchFieldException e) {
                // should not happen for enum constants
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    static <E extends Enum<E>> E fromIri(Class<E> enumType, String iriString) {
        if (iriString == null) {
            return null;
        }
        var mapping = IRI_TO_ENUM_CACHE.computeIfAbsent(enumType, EnumRdfValueResolver::buildIriToEnumMap);
        var result = mapping.get(iriString);
        if (result == null) {
            throw new IllegalArgumentException(
                    "No enum constant in %s matches IRI: %s".formatted(enumType.getSimpleName(), iriString));
        }
        return (E) result;
    }

    static IRI toIri(Enum<?> enumValue) {
        var mapping = ENUM_TO_IRI_CACHE.computeIfAbsent(enumValue.getDeclaringClass(), EnumRdfValueResolver::buildEnumToIriMap);
        var iriString = mapping.get(enumValue);
        if (iriString == null) {
            throw new IllegalArgumentException(
                    "Enum constant %s.%s has no RDF IRI mapping. Use @RdfValue or @RdfEnum.".formatted(
                            enumValue.getDeclaringClass().getSimpleName(), enumValue.name()));
        }
        return VF.createIRI(iriString);
    }

    private static Map<String, Enum<?>> buildIriToEnumMap(Class<?> enumType) {
        return Stream.of(enumType.getEnumConstants())
                .map(c -> (Enum<?>) c)
                .collect(Collectors.toMap(
                        c -> resolveIri(enumType, c),
                        c -> c,
                        (a, b) -> { throw new IllegalArgumentException(
                                "Duplicate IRI mapping in %s: constants '%s' and '%s' resolve to the same IRI".formatted(
                                        enumType.getSimpleName(), a.name(), b.name())); }));
    }

    private static Map<Enum<?>, String> buildEnumToIriMap(Class<?> enumType) {
        return Stream.of(enumType.getEnumConstants())
                .map(c -> (Enum<?>) c)
                .collect(Collectors.toMap(
                        c -> c,
                        c -> resolveIri(enumType, c)));
    }

    private static String resolveIri(Class<?> enumType, Enum<?> constant) {
        // Check for per-constant @RdfValue first
        try {
            var field = enumType.getField(constant.name());
            var rdfValue = field.getAnnotation(RdfValue.class);
            if (rdfValue != null) {
                return rdfValue.value();
            }
        } catch (NoSuchFieldException e) {
            // should not happen for enum constants
        }

        // Fall back to @RdfEnum base namespace + constant name
        var rdfEnum = enumType.getAnnotation(RdfEnum.class);
        if (rdfEnum != null) {
            return rdfEnum.value() + constant.name();
        }

        throw new IllegalArgumentException(
                "Enum constant %s.%s has no RDF IRI mapping. Use @RdfValue or @RdfEnum.".formatted(
                        enumType.getSimpleName(), constant.name()));
    }

    private EnumRdfValueResolver() {}
}
