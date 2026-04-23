package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves polymorphic dispatch for sealed {@code @Rdf} union interfaces.
 * <p>
 * A <em>union</em> is a sealed interface annotated with {@code @Rdf} whose permitted
 * subtypes each carry a distinct {@code @Type}. At read time, this resolver reads the
 * node's {@code rdf:type} triples and selects the unique permitted subtype whose
 * {@code @Type} matches. Multiple matches are reduced via Java subtype specificity;
 * truly ambiguous or missing/unknown types cause {@code resolve} to fail fast.
 * <p>
 * {@link #tryResolve} is the non-throwing variant for optional access: missing and
 * unknown types yield {@link Optional#empty()}, while programmer errors (malformed
 * permit, ambiguous match) still throw.
 */
final class UnionResolver {

    private static final Map<Class<?>, PermitIndex> CACHE = new ConcurrentHashMap<>();

    private UnionResolver() {}

    static boolean isUnion(Class<?> cl) {
        return cl != null
                && cl.isSealed()
                && cl.isAnnotationPresent(Rdf.class);
    }

    /**
     * Selects the permit whose {@code @Type} matches one of the node's {@code rdf:type}
     * IRIs. Throws {@link IllegalStateException} on missing type, unknown type, or
     * irreducibly ambiguous types.
     */
    static Class<?> resolve(Class<?> sealedType, RdfProxy proxy, DynamicResolver resolver) {
        return tryResolve(sealedType, proxy, resolver)
                .orElseThrow(() -> new IllegalStateException(
                        "Cannot resolve union %s for subject %s: no permitted subtype matches rdf:type %s. Permitted types: %s".formatted(
                                sealedType.getName(),
                                proxy.getIdResource(),
                                proxy.getType(),
                                index(sealedType).byTypeIri.keySet())));
    }

    /**
     * Non-throwing resolution. Returns empty when the node has no {@code rdf:type} or
     * when none of its types match any permit. Still throws for programmer errors
     * (missing {@code @Type} on a permit, ambiguous match between unrelated permits).
     */
    static Optional<Class<?>> tryResolve(Class<?> sealedType, RdfProxy proxy, DynamicResolver resolver) {
        var idx = index(sealedType);
        var actualTypes = proxy.getType();
        if (actualTypes.isEmpty()) {
            return Optional.empty();
        }

        var matches = new ArrayList<Class<?>>();
        for (var entry : idx.byTypeIri.entrySet()) {
            var iri = resolver.resolve(entry.getKey());
            if (actualTypes.contains(iri)) {
                matches.add(entry.getValue());
            }
        }

        if (matches.isEmpty()) {
            return Optional.empty();
        }
        if (matches.size() == 1) {
            return Optional.of(matches.get(0));
        }
        var specific = mostSpecific(matches);
        if (specific != null) {
            return Optional.of(specific);
        }
        throw new IllegalStateException(
                "Cannot resolve union %s for subject %s: rdf:type %s matches multiple unrelated permits %s".formatted(
                        sealedType.getName(), proxy.getIdResource(), actualTypes, matches));
    }

    private static Class<?> mostSpecific(List<Class<?>> matches) {
        for (var candidate : matches) {
            var isMostSpecific = true;
            for (var other : matches) {
                if (!other.isAssignableFrom(candidate)) {
                    isMostSpecific = false;
                    break;
                }
            }
            if (isMostSpecific) {
                return candidate;
            }
        }
        return null;
    }

    private static PermitIndex index(Class<?> sealedType) {
        return CACHE.computeIfAbsent(sealedType, UnionResolver::buildIndex);
    }

    private static PermitIndex buildIndex(Class<?> sealedType) {
        var permits = sealedType.getPermittedSubclasses();
        if (permits == null || permits.length == 0) {
            throw new IllegalStateException(
                    "Sealed union %s has no permitted subclasses".formatted(sealedType.getName()));
        }
        var byTypeIri = new HashMap<String, Class<?>>();
        for (var permit : permits) {
            if (!permit.isAnnotationPresent(Rdf.class)) {
                throw new IllegalStateException(
                        "Permit %s of union %s is not annotated with @Rdf".formatted(
                                permit.getName(), sealedType.getName()));
            }
            var typeAnn = permit.getAnnotation(Type.class);
            if (typeAnn == null) {
                throw new IllegalStateException(
                        "Permit %s of union %s is missing @Type; union dispatch requires each permit to declare its rdf:type".formatted(
                                permit.getName(), sealedType.getName()));
            }
            byTypeIri.put(typeAnn.value(), permit);
        }
        return new PermitIndex(Map.copyOf(byTypeIri));
    }

    private record PermitIndex(Map<String, Class<?>> byTypeIri) {}
}
