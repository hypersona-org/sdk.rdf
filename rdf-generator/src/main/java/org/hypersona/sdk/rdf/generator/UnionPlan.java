package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plan of synthetic sealed-interface unions to emit for a parsed ontology.
 * <p>
 * A union is generated per ({@link HsdShape}, {@link HsdPropertyDef}) pair where
 * {@link HsdPropertyDef#isUnion()} is {@code true}. The synthetic interface is named
 * {@code <Shape><Property>Value} and permits the shapes referenced by
 * {@link HsdPropertyDef#oneOfRefs()}.
 */
final class UnionPlan {

    record Union(String name, List<String> memberSimpleNames) {}

    private final List<Union> unions;
    /** memberShapeIri → synthetic union simple names this shape participates in */
    private final Map<String, List<String>> memberships;
    /** (shapeIri, pathIri) → synthetic union simple name */
    private final Map<PropertyKey, String> unionNameByProperty;

    private UnionPlan(List<Union> unions,
                      Map<String, List<String>> memberships,
                      Map<PropertyKey, String> unionNameByProperty) {
        this.unions = List.copyOf(unions);
        this.memberships = memberships;
        this.unionNameByProperty = unionNameByProperty;
    }

    static UnionPlan build(ParsedOntology ontology, Map<String, HsdShape> shapeIndex) {
        var unions = new ArrayList<Union>();
        var memberships = new LinkedHashMap<String, List<String>>();
        var unionNameByProperty = new LinkedHashMap<PropertyKey, String>();

        for (var shape : ontology.shapes()) {
            for (var prop : shape.properties()) {
                buildUnionForProperty(shape, prop, shapeIndex, unions, memberships, unionNameByProperty);
            }
        }

        return new UnionPlan(unions, memberships, unionNameByProperty);
    }

    private static void buildUnionForProperty(HsdShape shape, HsdPropertyDef prop,
                                               Map<String, HsdShape> shapeIndex,
                                               List<Union> unions,
                                               Map<String, List<String>> memberships,
                                               Map<PropertyKey, String> unionNameByProperty) {
        if (!prop.isUnion()) {
            return;
        }

        var unionName = shape.name() + capitalize(prop.name()) + "Value";
        var memberSimpleNames = resolveMembers(prop, unionName, shapeIndex, memberships);

        if (memberSimpleNames.isEmpty()) {
            return;
        }

        unions.add(new Union(unionName, memberSimpleNames));
        prop.pathIri().ifPresent(path ->
                unionNameByProperty.put(new PropertyKey(shape.getId().toString(), path), unionName));
    }

    private static List<String> resolveMembers(HsdPropertyDef prop, String unionName,
                                                Map<String, HsdShape> shapeIndex,
                                                Map<String, List<String>> memberships) {
        var memberSimpleNames = new ArrayList<String>();
        for (var memberIri : prop.oneOfRefs()) {
            var memberShape = shapeIndex.get(memberIri);
            if (memberShape == null) {
                continue;
            }
            memberSimpleNames.add(memberShape.name());
            memberships.computeIfAbsent(memberIri, k -> new ArrayList<>()).add(unionName);
        }
        return List.copyOf(memberSimpleNames);
    }

    List<Union> unions() {
        return unions;
    }

    boolean isMember(String shapeIri) {
        return memberships.containsKey(shapeIri);
    }

    List<String> unionsFor(String shapeIri) {
        return memberships.getOrDefault(shapeIri, List.of());
    }

    String unionNameFor(HsdShape shape, HsdPropertyDef prop) {
        var path = prop.pathIri().orElse(null);
        if (path == null) return null;
        return unionNameByProperty.get(new PropertyKey(shape.getId().toString(), path));
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private record PropertyKey(String shapeIri, String pathIri) {}
}
