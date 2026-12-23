package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonObject;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.util.Values;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.hypersona.sdk.rdf.generator.JsonSchemaNodes.BUILDERS;

/**
 * Generates JSON-LD context documents from a {@link ParsedOntology}.
 *
 * <p>Each shape produces a <em>type-scoped</em> context (JSON-LD 1.1): the shape's
 * property mappings are nested inside its type alias, so they only activate when
 * a document declares {@code "@type": "<ShapeName>"}. This lets the type alias act
 * as the canonical short name for the shape — usable both in JSON-LD documents and
 * in the {@code @type} const of the corresponding JSON Schema.
 *
 * <p>A shape's mappings include those it inherits through {@code hsd:extends}. A literal
 * property is coerced to its datatype when JSON cannot carry that datatype natively, so a plain
 * JSON string becomes a typed literal. An enumeration property maps each member's short name
 * to the member IRI, so a document can say {@code "status": "OPEN"}. A multi-valued property is a
 * {@code @set}, so it stays an array when framed. The context also defines the type-scoped terms of
 * every shape reached through {@code hsd:nodeShape} or {@code hsd:oneOf}, so an embedded node keeps
 * its properties. A nested shape without a target class has no type to scope its terms to: they become a
 * property-scoped {@code @context} on the property that reaches it. Those contexts repeat for every property on
 * the way, so an ontology with more than {@value #MAX_TERMS} terms is refused with an
 * {@link IllegalArgumentException}. The terms of each shape count once, inherited ones and the members of an
 * enumeration included, and again for every property that reaches an untyped shape.
 *
 * <pre>{@code
 * {
 *   "@context": {
 *     "Person": {
 *       "@id": "https://example.org/ontology#Person",
 *       "@context": {
 *         "xsd": "http://www.w3.org/2001/XMLSchema#",
 *         "name": "https://example.org/ontology#name",
 *         "born": { "@id": "https://example.org/ontology#born", "@type": "xsd:date" },
 *         "address": { "@id": "...", "@type": "@id" },
 *         "status": { "@id": "...", "@type": "@vocab", "@context": { "active": "..." } }
 *       }
 *     },
 *     "Address": { "@id": "https://example.org/ontology#Address", "@context": { "city": "..." } }
 *   }
 * }
 * }</pre>
 */
public class JsonLdContextGenerator {

    /**
     * The most terms one ontology may have: the terms of each shape, inherited ones and the members of an
     * enumeration included, and again for every property that reaches an untyped shape. The terms of a typed shape
     * count once, however many contexts define them too.
     */
    static final int MAX_TERMS = 1_000_000;

    private static final String TYPE = "@type";
    private static final String CONTEXT = "@context";
    private static final String XSD_PREFIX = "xsd";
    private static final String XSD_NAMESPACE = "http://www.w3.org/2001/XMLSchema#";

    /**
     * Returns one context document, {@code {"@context": ...}}, per shape, keyed by the shape IRI.
     */
    public Map<IRI, JsonObject> contexts(ParsedOntology ontology) {
        var terms = shapeTerms(ontology);
        var contexts = new LinkedHashMap<IRI, JsonObject>();
        for (var shape : ontology.shapes()) {
            var document = new LinkedHashMap<String, Object>();
            document.put(CONTEXT, buildContext(shape, terms));
            contexts.put(Values.iri(shape.getId().toString()), BUILDERS.createObjectBuilder(document).build());
        }
        return contexts;
    }

    /**
     * Writes {@link #contexts} to {@code <ShapeName>.context.jsonld} files under {@code outputDir}.
     */
    public List<Path> generate(ParsedOntology ontology, Path outputDir) throws IOException {
        var shapes = ontology.shapesByIri();
        var generatedFiles = new ArrayList<Path>();
        Files.createDirectories(outputDir);
        for (var context : contexts(ontology).entrySet()) {
            var name = shapes.get(context.getKey().stringValue()).name();
            generatedFiles.add(PrettyJson.write(outputDir.resolve(name + ".context.jsonld"), context.getValue()));
        }
        return generatedFiles;
    }

    private record ShapeTerms(String name, Optional<String> targetClass, Map<String, Object> mappings,
                              Set<String> nested) {}

    private Map<String, ShapeTerms> shapeTerms(ParsedOntology ontology) {
        var collector = new MappingCollector(ontology.shapesByIri(), ontology.enumerationsByIri());
        var terms = new LinkedHashMap<String, ShapeTerms>();
        for (var shape : ontology.shapes()) {
            var properties = new LinkedHashMap<String, Object>();
            var nested = new LinkedHashSet<String>();
            collector.collect(shape.getId().toString(), properties, nested, new HashSet<>());
            terms.put(shape.getId().toString(),
                    new ShapeTerms(shape.name(), shape.targetClass(), withXsdPrefixIfUsed(properties), nested));
        }
        return terms;
    }

    private Map<String, Object> buildContext(HsdShape shape, Map<String, ShapeTerms> terms) {
        var context = new LinkedHashMap<String, Object>();
        var root = shape.getId().toString();
        var pending = new ArrayDeque<String>();
        pending.add(root);
        var seen = new HashSet<String>();
        while (!pending.isEmpty()) {
            var id = pending.poll();
            var current = terms.get(id);
            if (current != null && seen.add(id) && addTerms(context, current, id.equals(root))) {
                pending.addAll(current.nested());
            }
        }
        return context;
    }

    /**
     * Adds one shape's terms to the context: type-scoped when the shape has a target class, flat for a root
     * shape without one. Returns whether the shapes it nests should be added too.
     */
    private static boolean addTerms(Map<String, Object> context, ShapeTerms current, boolean isRoot) {
        if (current.targetClass().isPresent()) {
            var typeScoped = new LinkedHashMap<String, Object>();
            typeScoped.put("@id", current.targetClass().get());
            if (!current.mappings().isEmpty()) {
                typeScoped.put(CONTEXT, current.mappings());
            }
            context.put(current.name(), typeScoped);
            return true;
        }
        if (isRoot) {
            context.putAll(current.mappings());
            return true;
        }
        return false;
    }

    private record ShapeProperties(Optional<String> parent, List<Property> properties, boolean untyped) {}

    /** A property as read from the ontology. Its definition is empty when it has no {@code hsd:path}. */
    private record Property(String name, Map<String, Object> definition, Optional<String> nodeShape,
                            List<String> oneOf) {

        /** The term of the property and those of the members of its enumeration. */
        int terms() {
            return definition.get(CONTEXT) instanceof Map<?, ?> members ? 1 + members.size() : 1;
        }
    }

    /** Collects the mappings of the shapes of one ontology, and counts them against {@link #MAX_TERMS}. */
    private static final class MappingCollector {

        private final Map<String, HsdShape> shapes;
        private final Map<String, HsdEnumeration> enumerations;
        /** The proxies read the model on every call, so each shape and each enumeration is read once. */
        private final Map<String, ShapeProperties> propertiesByShape = new HashMap<>();
        private final Map<String, Map<String, Object>> membersByEnumeration = new HashMap<>();
        private final Set<String> untypedInProgress = new HashSet<>();
        private int count;

        MappingCollector(Map<String, HsdShape> shapes, Map<String, HsdEnumeration> enumerations) {
            this.shapes = shapes;
            this.enumerations = enumerations;
        }

        void collect(String shape, Map<String, Object> mappings, Set<String> nested, Set<String> visited) {
            if (!shapes.containsKey(shape) || !visited.add(shape)) {
                return;
            }
            var current = properties(shape);
            current.parent().ifPresent(parent -> collect(parent, mappings, nested, visited));
            for (var property : current.properties()) {
                count(property.terms());
                if (!property.definition().isEmpty()) {
                    mappings.put(property.name(), withUntypedTerms(property, nested));
                }
                property.nodeShape().ifPresent(nested::add);
                nested.addAll(property.oneOf());
            }
        }

        private ShapeProperties properties(String shape) {
            return propertiesByShape.computeIfAbsent(shape, iri -> read(shapes.get(iri)));
        }

        private ShapeProperties read(HsdShape shape) {
            var properties = shape.properties().stream()
                    .map(prop -> new Property(prop.name(),
                            prop.pathIri().map(path -> definition(prop, path, memberTerms(prop))).orElseGet(Map::of),
                            prop.nodeShapeRef(), prop.oneOfRefs()))
                    .toList();
            return new ShapeProperties(shape.extendsShape(), properties, shape.targetClass().isEmpty());
        }

        /** The terms of the enumeration a property takes its values from, if it has one. */
        private Optional<Map<String, Object>> memberTerms(HsdPropertyDef prop) {
            if (prop.isUnion() || prop.isUri() || prop.isAnyValue()) {
                return Optional.empty();
            }
            return prop.enumerationRef().filter(enumerations::containsKey)
                    .map(iri -> membersByEnumeration.computeIfAbsent(iri, key -> {
                        var terms = new LinkedHashMap<String, Object>();
                        enumerations.get(key).members()
                                .forEach(member -> terms.put(member.name(), member.getId().toString()));
                        return terms;
                    }));
        }

        private void count(int terms) {
            count += terms;
            if (count > MAX_TERMS) {
                throw new IllegalArgumentException(("This ontology has more than %d JSON-LD terms, counting those of "
                        + "an untyped shape for every property that reaches it").formatted(MAX_TERMS));
            }
        }

        /**
         * The terms of a nested shape without a target class. Such a node has no type to scope its terms to, so
         * they become a property-scoped context of the property that reaches it. The shapes it nests in turn are
         * added to {@code nested}, so a typed shape further down keeps its type-scoped terms.
         */
        private Map<String, Object> untypedTerms(String shape, Set<String> nested) {
            if (!shapes.containsKey(shape) || !properties(shape).untyped() || !untypedInProgress.add(shape)) {
                return Map.of();
            }
            try {
                var terms = new LinkedHashMap<String, Object>();
                collect(shape, terms, nested, new HashSet<>());
                return withXsdPrefixIfUsed(terms);
            } finally {
                untypedInProgress.remove(shape);
            }
        }

        private Object withUntypedTerms(Property property, Set<String> nested) {
            var terms = property.nodeShape().map(shape -> untypedTerms(shape, nested)).orElseGet(Map::of);
            var definition = property.definition();
            if (!terms.isEmpty()) {
                definition = new LinkedHashMap<>(definition);
                definition.put(CONTEXT, terms);
            }
            return definition.size() == 1 ? definition.get("@id") : definition;
        }
    }

    /** The expanded term definition of a property, without the terms of an untyped shape it may nest. */
    private static Map<String, Object> definition(HsdPropertyDef prop, String path,
                                                  Optional<Map<String, Object>> memberTerms) {
        var definition = new LinkedHashMap<String, Object>();
        definition.put("@id", path);
        coercion(prop, memberTerms.isPresent()).ifPresent(type -> definition.put(TYPE, type));
        if (prop.isMultiValued()) {
            definition.put("@container", "@set");
        }
        memberTerms.ifPresent(terms -> definition.put(CONTEXT, terms));
        return definition;
    }

    /**
     * The {@code @type} of a term. A property that takes any RDF value has none: a string stays a string, an IRI
     * frames as a node object and any other literal as a value object that names its datatype.
     */
    private static Optional<String> coercion(HsdPropertyDef prop, boolean enumerated) {
        if (prop.isAnyValue()) {
            return Optional.empty();
        }
        if (enumerated) {
            return Optional.of("@vocab");
        }
        if (prop.isUnion() || prop.isUri() || prop.isEnumeration() || prop.isNestedShape()) {
            return Optional.of("@id");
        }
        return prop.datatype().map(Values::iri).map(LiteralDatatype::of).filter(LiteralDatatype::coerced)
                .map(datatype -> datatype.json() == LiteralDatatype.JsonForm.JSON
                        ? "@json" : compactXsd(datatype.iri().stringValue()));
    }

    private static String compactXsd(String datatype) {
        return datatype.startsWith(XSD_NAMESPACE)
                ? XSD_PREFIX + ":" + datatype.substring(XSD_NAMESPACE.length())
                : datatype;
    }

    private static Map<String, Object> withXsdPrefixIfUsed(Map<String, Object> mappings) {
        var usesXsd = mappings.values().stream()
                .anyMatch(value -> value instanceof Map<?, ?> definition
                        && definition.get(TYPE) instanceof String type
                        && type.startsWith(XSD_PREFIX + ":"));
        if (!usesXsd) {
            return mappings;
        }
        var prefixed = new LinkedHashMap<String, Object>();
        prefixed.put(XSD_PREFIX, XSD_NAMESPACE);
        prefixed.putAll(mappings);
        return prefixed;
    }
}
