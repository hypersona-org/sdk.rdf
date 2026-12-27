/*
 * Copyright 2020 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modified by Thundr: based on com.apicatalog.jsonld.serialization.QuadsToJsonld
 * of titanium-json-ld 1.7.0, moved to the native types of 2.0 and to RDF4J
 * statements, without the base direction. Adding a value to a property or a list
 * takes the same time however many it has.
 */
package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jsonld.lang.Keywords;
import com.apicatalog.jsonld.lang.Terms;
import com.apicatalog.web.uri.BlankNode;
import jakarta.json.stream.JsonParser;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.hypersona.sdk.rdf.exceptions.JsonLdException;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Makes the expanded JSON-LD document of a model: the <a href="https://www.w3.org/TR/json-ld11-api/#serialize-rdf-as-json-ld-algorithm">
 * Serialize RDF as JSON-LD algorithm</a>.
 *
 * <p>Titanium has one too, {@code QuadsToJsonLd}. Version 2.0.1 of it writes the keys of a node in an order that differs
 * from one start of the JVM to the next, so two servers would write the same model as different text, and it reads the
 * boolean {@code 1} as {@code true}, which changes the literal. This one writes what Titanium 1.7 wrote, in the same order.
 */
final class ExpandedDocumentBuilder {

    /** The one place a blank node is named as an object. */
    private record Reference(String graph, String subject, String property, Map<String, Object> value) {
    }

    /** A blank node that is named more than once cannot be a part of a list. */
    private static final Reference SEVERAL = new Reference(null, null, null, null);

    private final boolean useNativeTypes;

    /** The nodes of each graph by name, and the {@link DistinctValues} of each property of a node. */
    private final Map<String, Map<String, Map<String, Object>>> graphs = new LinkedHashMap<>();
    private final Map<String, List<Reference>> listEnds = new HashMap<>();
    private final Map<String, Reference> references = new HashMap<>();

    private ExpandedDocumentBuilder(boolean useNativeTypes) {
        this.useNativeTypes = useNativeTypes;
        graphs.put(Keywords.DEFAULT, new LinkedHashMap<>());
    }

    /**
     * @throws JsonLdException when an {@code rdf:JSON} literal does not hold JSON
     */
    static List<Object> build(Model model, boolean useNativeTypes) {
        ExpandedDocumentBuilder builder = new ExpandedDocumentBuilder(useNativeTypes);
        // The default graph first, then each named graph as a whole.
        model.filter(null, null, null, (Resource) null).forEach(statement -> builder.add(Keywords.DEFAULT, statement));
        model.contexts().stream().filter(Objects::nonNull).forEach(graph ->
                model.filter(null, null, null, graph).forEach(statement -> builder.add(name(graph), statement)));
        builder.graphs.keySet().forEach(builder::makeLists);
        return builder.document();
    }

    private void add(String graph, Statement statement) {
        if (!Keywords.DEFAULT.equals(graph)) {
            node(Keywords.DEFAULT, graph);
        }
        String subject = name(statement.getSubject());
        Map<String, Object> node = node(graph, subject);
        Value object = statement.getObject();
        String property = statement.getPredicate().stringValue();
        if (object instanceof Literal literal) {
            values(node, property).addIfAbsent(value(literal));
        } else if (object instanceof Resource resource) {
            String id = name(resource);
            node(graph, id);
            if (RDF.TYPE.equals(statement.getPredicate())) {
                values(node, Keywords.TYPE).append(id);
            } else {
                // Not only the id: it becomes the list when the resource turns out to be the start of one.
                Map<String, Object> value = new LinkedHashMap<>();
                value.put(Keywords.ID, id);
                values(node, property).addIfAbsent(value);
                refer(resource, id, new Reference(graph, subject, property, value));
            }
        } else {
            throw new IllegalArgumentException("Object must be either a Resource or a Literal: " + object);
        }
    }

    private void refer(Resource object, String id, Reference reference) {
        if (RDF.NIL.equals(object)) {
            listEnds.computeIfAbsent(reference.graph(), name -> new ArrayList<>()).add(reference);
        } else if (object.isBNode()) {
            references.merge(id, reference, (one, other) -> SEVERAL);
        }
    }

    private Map<String, Object> node(String graph, String id) {
        return graphs.computeIfAbsent(graph, name -> new LinkedHashMap<>()).computeIfAbsent(id, name -> {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put(Keywords.ID, id);
            return node;
        });
    }

    private static DistinctValues values(Map<String, Object> node, String property) {
        return (DistinctValues) node.computeIfAbsent(property, name -> new DistinctValues());
    }

    /** Writes each chain of {@code rdf:first} and {@code rdf:rest} as the list it stands for, from its end back. */
    private void makeLists(String graph) {
        Map<String, Map<String, Object>> nodes = graphs.get(graph);
        for (Reference end : listEnds.getOrDefault(graph, List.of())) {
            List<Object> items = new ArrayList<>();
            List<String> places = new ArrayList<>();
            Reference head = end;
            Map<String, Object> node = nodeOf(head);
            while (node != null && RDF.REST.stringValue().equals(head.property()) && isPlace(node)) {
                String id = (String) node.get(Keywords.ID);
                items.add(only(node, RDF.FIRST));
                places.add(id);
                head = references.get(id);
                node = nodeOf(head);
            }
            Collections.reverse(items);
            head.value().remove(Keywords.ID);
            head.value().put(Keywords.LIST, items);
            places.forEach(nodes::remove);
        }
    }

    private Map<String, Object> nodeOf(Reference reference) {
        return graphs.get(reference.graph()).get(reference.subject());
    }

    /** Whether a node says nothing else than its place in one list. */
    private boolean isPlace(Map<String, Object> node) {
        String id = (String) node.get(Keywords.ID);
        return BlankNode.isWellFormed(id)
                && references.getOrDefault(id, SEVERAL) != SEVERAL
                && only(node, RDF.FIRST) != null
                && only(node, RDF.REST) != null
                && (node.size() == 3
                        || node.size() == 4 && RDF.LIST.stringValue().equals(only(node, Keywords.TYPE)));
    }

    private static Object only(Map<String, Object> node, IRI property) {
        return only(node, property.stringValue());
    }

    /** The value of a property that has one, or {@code null}. */
    private static Object only(Map<String, Object> node, String property) {
        return node.get(property) instanceof DistinctValues values && values.asList().size() == 1
                ? values.asList().getFirst()
                : null;
    }

    private List<Object> document() {
        List<Object> document = new ArrayList<>();
        graphs.get(Keywords.DEFAULT).forEach((id, node) -> {
            Map<String, Object> written = written(node);
            if (graphs.containsKey(id)) {
                List<Object> graph = new ArrayList<>();
                graphs.get(id).values().stream().map(ExpandedDocumentBuilder::written)
                        .filter(ExpandedDocumentBuilder::saysSomething).forEach(graph::add);
                written.put(Keywords.GRAPH, graph);
            }
            if (saysSomething(written)) {
                document.add(written);
            }
        });
        return document;
    }

    private static Map<String, Object> written(Map<String, Object> node) {
        Map<String, Object> written = LinkedHashMap.newLinkedHashMap(node.size() + 1);
        node.forEach((key, value) -> written.put(key, value instanceof DistinctValues values ? values.asList() : value));
        return written;
    }

    private static boolean saysSomething(Map<String, Object> node) {
        return node.size() > 1;
    }

    private Map<String, Object> value(Literal literal) {
        String datatype = literal.getDatatype().stringValue();
        Map<String, Object> value = new LinkedHashMap<>();
        if (literal.getLanguage().isPresent()) {
            value.put(Keywords.LANGUAGE, literal.getLanguage().get());
            value.put(Keywords.VALUE, literal.getLabel());
        } else if (RDF.JSON.stringValue().equals(datatype)) {
            value.put(Keywords.VALUE, parseJson(literal.getLabel()));
            value.put(Keywords.TYPE, Keywords.JSON);
        } else if (Terms.XSD_STRING.equals(datatype)) {
            value.put(Keywords.VALUE, literal.getLabel());
        } else {
            Object converted = useNativeTypes ? nativeValue(literal.getLabel(), datatype) : null;
            value.put(Keywords.VALUE, converted == null ? literal.getLabel() : converted);
            if (converted == null) {
                value.put(Keywords.TYPE, datatype);
            }
        }
        return value;
    }

    /** The JSON number or boolean a literal stands for, or {@code null} when it stands for none or JSON cannot hold it. */
    private static Object nativeValue(String label, String datatype) {
        try {
            return switch (datatype) {
                case Terms.XSD_BOOLEAN -> nativeBoolean(label);
                case Terms.XSD_INTEGER, Terms.XSD_INT, Terms.XSD_LONG -> Long.valueOf(label);
                case Terms.XSD_DOUBLE, Terms.XSD_FLOAT -> finite(Double.parseDouble(label));
                default -> null;
            };
        } catch (NumberFormatException _) {
            return null;
        }
    }

    private static Object nativeBoolean(String label) {
        if ("true".equalsIgnoreCase(label)) {
            return Boolean.TRUE;
        }
        return "false".equalsIgnoreCase(label) ? Boolean.FALSE : null;
    }

    private static Object finite(double number) {
        return Double.isFinite(number) ? number : null;
    }

    private static Object parseJson(String text) {
        try (JsonParser parser = JsonLdDocuments.JSON.createParser(new StringReader(text))) {
            parser.next();
            return JsonLdDocuments.toNative(parser.getValue());
        } catch (RuntimeException e) {
            throw new JsonLdException("Failed to map rdf to json-array: invalid JSON literal", e);
        }
    }

    /** How a JSON-LD document names {@code resource}. */
    private static String name(Resource resource) {
        if (resource.isBNode()) {
            return "_:" + resource.stringValue();
        }
        if (resource.isIRI()) {
            return resource.stringValue();
        }
        throw new IllegalArgumentException("Resource must be either a BNode or an IRI: " + resource);
    }
}
