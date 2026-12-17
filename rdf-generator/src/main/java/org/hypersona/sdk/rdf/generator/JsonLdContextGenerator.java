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
import java.util.HashSet;
import java.util.LinkedHashMap;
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
 * property-scoped {@code @context} on the property that reaches it.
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
                              List<String> nested) {}

    private Map<String, ShapeTerms> shapeTerms(ParsedOntology ontology) {
        var shapes = ontology.shapesByIri();
        var enumerations = ontology.enumerationsByIri();
        var terms = new LinkedHashMap<String, ShapeTerms>();
        for (var shape : ontology.shapes()) {
            var properties = new LinkedHashMap<String, Object>();
            var nested = new ArrayList<String>();
            collectMappings(shape, shapes, enumerations, properties, nested, new HashSet<>(), new HashSet<>());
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

    private void collectMappings(HsdShape shape,
                                 Map<String, HsdShape> shapes,
                                 Map<String, HsdEnumeration> enumerations,
                                 Map<String, Object> mappings,
                                 List<String> nested,
                                 Set<String> visited,
                                 Set<String> untypedInProgress) {
        if (!visited.add(shape.getId().toString())) {
            return;
        }
        shape.extendsShape().map(shapes::get).ifPresent(parent ->
                collectMappings(parent, shapes, enumerations, mappings, nested, visited, untypedInProgress));
        for (var prop : shape.properties()) {
            prop.pathIri().ifPresent(path -> mappings.put(prop.name(),
                    mapping(prop, path, enumerations, untypedTerms(prop, shapes, enumerations, nested,
                            untypedInProgress))));
            prop.nodeShapeRef().ifPresent(nested::add);
            nested.addAll(prop.oneOfRefs());
        }
    }

    /**
     * The terms of a nested shape without a target class. Such a node has no type to scope its terms to, so they
     * become a property-scoped context of the property that reaches it. The shapes it nests in turn are added to
     * {@code nested}, so a typed shape further down keeps its type-scoped terms.
     */
    private Optional<Map<String, Object>> untypedTerms(HsdPropertyDef prop,
                                                       Map<String, HsdShape> shapes,
                                                       Map<String, HsdEnumeration> enumerations,
                                                       List<String> nested,
                                                       Set<String> untypedInProgress) {
        var target = prop.nodeShapeRef().map(shapes::get).filter(shape -> shape.targetClass().isEmpty());
        if (target.isEmpty() || !untypedInProgress.add(target.get().getId().toString())) {
            return Optional.empty();
        }
        try {
            var terms = new LinkedHashMap<String, Object>();
            collectMappings(target.get(), shapes, enumerations, terms, nested, new HashSet<>(), untypedInProgress);
            return terms.isEmpty() ? Optional.empty() : Optional.of(withXsdPrefixIfUsed(terms));
        } finally {
            untypedInProgress.remove(target.get().getId().toString());
        }
    }

    private Object mapping(HsdPropertyDef prop, String path, Map<String, HsdEnumeration> enumerations,
                           Optional<Map<String, Object>> untyped) {
        var definition = new LinkedHashMap<String, Object>();
        definition.put("@id", path);
        var enumeration = prop.isUnion() || prop.isUri() || prop.isAnyValue()
                ? Optional.<HsdEnumeration>empty()
                : prop.enumerationRef().map(enumerations::get);
        coercion(prop, enumeration.isPresent()).ifPresent(type -> definition.put(TYPE, type));
        if (prop.isMultiValued()) {
            definition.put("@container", "@set");
        }
        enumeration.ifPresent(members -> {
            var terms = new LinkedHashMap<String, Object>();
            members.members().forEach(member -> terms.put(member.name(), member.getId().toString()));
            definition.put(CONTEXT, terms);
        });
        untyped.ifPresent(terms -> definition.put(CONTEXT, terms));
        return definition.size() == 1 ? path : definition;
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
