package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdShape;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Profile IRIs declared with {@code hsd:jsonLdContext}, including those inherited through {@code hsd:extends}.
 */
final class JsonLdContexts {

    private JsonLdContexts() {
    }

    /**
     * Parent contexts first, then this shape's own. A repeated IRI stays where it first appeared,
     * which is the JSON-LD array order a child uses to override.
     */
    static List<String> flatten(HsdShape shape, Map<String, HsdShape> shapes) {
        var contexts = new LinkedHashSet<String>();
        collect(shape, shapes, new HashSet<>(), contexts);
        return List.copyOf(contexts);
    }

    private static void collect(HsdShape shape, Map<String, HsdShape> shapes,
                                Set<String> visited, LinkedHashSet<String> contexts) {
        if (!visited.add(shape.getId().toString())) {
            return;
        }
        shape.extendsShape().map(shapes::get)
                .ifPresent(parent -> collect(parent, shapes, visited, contexts));
        contexts.addAll(shape.jsonLdContexts());
    }
}
