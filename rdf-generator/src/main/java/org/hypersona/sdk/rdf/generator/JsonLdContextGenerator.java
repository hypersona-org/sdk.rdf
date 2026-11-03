package org.hypersona.sdk.rdf.generator;

import jakarta.json.JsonObject;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.datatypes.XMLDatatypeUtil;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;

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
 * its properties.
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

    private static final String XSD_PREFIX = "xsd";
    private static final String XSD_NAMESPACE = "http://www.w3.org/2001/XMLSchema#";
    private static final String RDF_LANG_STRING = "http://www.w3.org/1999/02/22-rdf-syntax-ns#langString";

    /**
     * Returns one context document, {@code {"@context": ...}}, per shape, keyed by the shape IRI.
     */
    public Map<IRI, JsonObject> contexts(ParsedOntology ontology) {
        var terms = shapeTerms(ontology);
        var contexts = new LinkedHashMap<IRI, JsonObject>();
        for (var shape : ontology.shapes()) {
            var document = new LinkedHashMap<String, Object>();
            document.put("@context", buildContext(shape, terms));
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
     * A shape's term definitions, inherited ones included, and the shapes its properties embed.
     */
    private record ShapeTerms(String name, Optional<String> targetClass, Map<String, Object> mappings,
                              List<String> nested) {}

    private Map<String, ShapeTerms> shapeTerms(ParsedOntology ontology) {
        var shapes = ontology.shapesByIri();
        var enumerations = ontology.enumerationsByIri();
        var terms = new LinkedHashMap<String, ShapeTerms>();
        for (var shape : ontology.shapes()) {
            var properties = new LinkedHashMap<String, Object>();
            var nested = new ArrayList<String>();
            collectMappings(shape, shapes, enumerations, properties, nested, new HashSet<>());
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
            if (current == null || !seen.add(id)) {
                continue;
            }
            if (current.targetClass().isPresent()) {
                var typeScoped = new LinkedHashMap<String, Object>();
                typeScoped.put("@id", current.targetClass().get());
                if (!current.mappings().isEmpty()) {
                    typeScoped.put("@context", current.mappings());
                }
                context.put(current.name(), typeScoped);
            } else if (id.equals(root)) {
                context.putAll(current.mappings());
            } else {
                continue;
            }
            pending.addAll(current.nested());
        }
        return context;
    }

    private void collectMappings(HsdShape shape,
                                 Map<String, HsdShape> shapes,
                                 Map<String, HsdEnumeration> enumerations,
                                 Map<String, Object> mappings,
                                 List<String> nested,
                                 Set<String> visited) {
        if (!visited.add(shape.getId().toString())) {
            return;
        }
        shape.extendsShape().map(shapes::get)
                .ifPresent(parent -> collectMappings(parent, shapes, enumerations, mappings, nested, visited));
        for (var prop : shape.properties()) {
            prop.pathIri().ifPresent(path -> mappings.put(prop.name(), mapping(prop, path, enumerations)));
            prop.nodeShapeRef().ifPresent(nested::add);
            nested.addAll(prop.oneOfRefs());
        }
    }

    private Object mapping(HsdPropertyDef prop, String path, Map<String, HsdEnumeration> enumerations) {
        var definition = new LinkedHashMap<String, Object>();
        definition.put("@id", path);
        var enumeration = prop.isUnion() || prop.isUri()
                ? Optional.<HsdEnumeration>empty()
                : prop.enumerationRef().map(enumerations::get);
        if (enumeration.isPresent()) {
            definition.put("@type", "@vocab");
        } else if (prop.isUnion() || prop.isUri() || prop.isEnumeration() || prop.isNestedShape()) {
            definition.put("@type", "@id");
        } else {
            prop.datatype().filter(JsonLdContextGenerator::isCoerced)
                    .ifPresent(datatype -> definition.put("@type", compactXsd(datatype)));
        }
        if (prop.isMultiValued()) {
            definition.put("@container", "@set");
        }
        enumeration.ifPresent(members -> {
            var terms = new LinkedHashMap<String, Object>();
            members.members().forEach(member -> terms.put(member.name(), member.getId().toString()));
            definition.put("@context", terms);
        });
        return definition.size() == 1 ? path : definition;
    }

    /**
     * JSON carries numbers and booleans natively, and the RDF-to-JSON-LD native-types option turns those
     * literals back into JSON natives, which a coerced term would no longer compact.
     */
    private static boolean isCoerced(String datatype) {
        var iri = Values.iri(datatype);
        return !(datatype.equals(HsdVocabulary.XSD_STRING)
                || datatype.equals(RDF_LANG_STRING)
                || XMLDatatypeUtil.isIntegerDatatype(iri)
                || iri.equals(XSD.BOOLEAN)
                || iri.equals(XSD.DOUBLE)
                || iri.equals(XSD.FLOAT));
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
