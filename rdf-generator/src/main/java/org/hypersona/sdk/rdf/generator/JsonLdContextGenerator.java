package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonObject;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.util.Values;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * property whose datatype is not {@code xsd:string} is coerced to its datatype, so a plain
 * JSON string becomes a typed literal. An enumeration property maps each member's short name
 * to the member IRI, so a document can say {@code "status": "OPEN"}.
 *
 * <pre>{@code
 * {
 *   "@context": {
 *     "Person": {
 *       "@id": "https://example.org/ontology#Person",
 *       "@context": {
 *         "xsd": "http://www.w3.org/2001/XMLSchema#",
 *         "name": "https://example.org/ontology#name",
 *         "age": { "@id": "https://example.org/ontology#age", "@type": "xsd:integer" },
 *         "address": { "@id": "...", "@type": "@id" },
 *         "status": { "@id": "...", "@type": "@vocab", "@context": { "active": "..." } }
 *       }
 *     }
 *   }
 * }
 * }</pre>
 */
public class JsonLdContextGenerator {

    private static final String XSD_PREFIX = "xsd";
    private static final String XSD_NAMESPACE = "http://www.w3.org/2001/XMLSchema#";
    private static final String RDF_LANG_STRING = "http://www.w3.org/1999/02/22-rdf-syntax-ns#langString";

    /**
     * Returns one context document, {@code {"@context": ...}}, per shape, keyed by the shape IRI.
     */
    public Map<IRI, JsonObject> contexts(ParsedOntology ontology) {
        var shapes = ontology.shapesByIri();
        var enumerations = ontology.enumerationsByIri();
        var contexts = new LinkedHashMap<IRI, JsonObject>();
        for (var shape : ontology.shapes()) {
            var document = new LinkedHashMap<String, Object>();
            document.put("@context", buildContext(shape, shapes, enumerations));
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

    /**
     * If the shape has a {@code targetClass}, the result is a single-entry map keyed by the
     * shape's short name with a type-scoped value carrying the property mappings. Otherwise
     * it is a flat property-mapping context (no type scope).
     */
    private Map<String, Object> buildContext(HsdShape shape,
                                             Map<String, HsdShape> shapes,
                                             Map<String, HsdEnumeration> enumerations) {
        var properties = new LinkedHashMap<String, Object>();
        collectMappings(shape, shapes, enumerations, properties, new HashSet<>());
        var mappings = withXsdPrefixIfUsed(properties);

        return shape.targetClass()
                .<Map<String, Object>>map(targetClass -> {
                    var typeScoped = new LinkedHashMap<String, Object>();
                    typeScoped.put("@id", targetClass);
                    if (!mappings.isEmpty()) {
                        typeScoped.put("@context", mappings);
                    }

                    var outer = new LinkedHashMap<String, Object>();
                    outer.put(shape.name(), typeScoped);
                    return outer;
                })
                .orElse(mappings);
    }

    private void collectMappings(HsdShape shape,
                                 Map<String, HsdShape> shapes,
                                 Map<String, HsdEnumeration> enumerations,
                                 Map<String, Object> mappings,
                                 Set<String> visited) {
        if (!visited.add(shape.getId().toString())) {
            return;
        }
        shape.extendsShape().map(shapes::get)
                .ifPresent(parent -> collectMappings(parent, shapes, enumerations, mappings, visited));
        for (var prop : shape.properties()) {
            prop.pathIri().ifPresent(path -> mappings.put(prop.name(), mapping(prop, path, enumerations)));
        }
    }

    private Object mapping(HsdPropertyDef prop, String path, Map<String, HsdEnumeration> enumerations) {
        if (prop.isUnion() || prop.isUri()) {
            return termDefinition(path, "@id");
        }
        var enumeration = prop.enumerationRef().map(enumerations::get);
        if (enumeration.isPresent()) {
            var members = new LinkedHashMap<String, Object>();
            enumeration.get().members().forEach(member -> members.put(member.name(), member.getId().toString()));
            var definition = termDefinition(path, "@vocab");
            definition.put("@context", members);
            return definition;
        }
        if (prop.isEnumeration() || prop.isNestedShape()) {
            return termDefinition(path, "@id");
        }
        return prop.datatype()
                .filter(datatype -> !datatype.equals(HsdVocabulary.XSD_STRING) && !datatype.equals(RDF_LANG_STRING))
                .<Object>map(datatype -> termDefinition(path, compactXsd(datatype)))
                .orElse(path);
    }

    private static Map<String, Object> termDefinition(String path, String type) {
        var definition = new LinkedHashMap<String, Object>();
        definition.put("@id", path);
        definition.put("@type", type);
        return definition;
    }

    private static String compactXsd(String datatype) {
        return datatype.startsWith(XSD_NAMESPACE)
                ? XSD_PREFIX + ":" + datatype.substring(XSD_NAMESPACE.length())
                : datatype;
    }

    private static Map<String, Object> withXsdPrefixIfUsed(Map<String, Object> mappings) {
        var usesXsd = mappings.values().stream()
                .anyMatch(value -> value instanceof Map<?, ?> definition
                        && definition.get("@type") instanceof String type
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
