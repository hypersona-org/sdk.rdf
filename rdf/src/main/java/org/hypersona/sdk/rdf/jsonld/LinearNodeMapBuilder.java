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
 * Modified by Thundr: copied from com.apicatalog.jsonld.flattening.NodeMapBuilder
 * of titanium-json-ld 1.7.0 and moved to the native types of 2.0. Property values
 * and @type values collect in a DistinctValues. The node map holds a placeholder
 * per entry until the build ends, when each finished list replaces it.
 */
package org.hypersona.sdk.rdf.jsonld;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;

import com.apicatalog.jsonld.JsonLdException;
import com.apicatalog.jsonld.JsonLdException.ErrorCode;
import com.apicatalog.jsonld.flattening.NodeMap;
import com.apicatalog.jsonld.lang.JsonLdAdapter;
import com.apicatalog.jsonld.lang.Keywords;
import com.apicatalog.web.uri.BlankNode;

final class LinearNodeMapBuilder {

    /** The values of one entry, which stands in for them in the node map until the build ends. */
    private record PendingArray(String graph, String subject, String property, DistinctValues values) {
    }

    private final Object element;
    private final NodeMap nodeMap;
    private final List<PendingArray> values;

    private String activeGraph;
    private String activeSubject;
    private String activeProperty;
    private Map<String, Object> referencedNode;
    private List<Object> list;

    private LinearNodeMapBuilder(final Object element, final NodeMap nodeMap, final List<PendingArray> values) {
        this.element = element;
        this.nodeMap = nodeMap;
        this.values = values;

        this.activeGraph = Keywords.DEFAULT;
        this.activeSubject = null;
        this.activeProperty = null;
        this.list = null;
        this.referencedNode = null;
    }

    static NodeMap build(final Collection<?> expanded) throws JsonLdException {
        final NodeMap nodeMap = new NodeMap();
        final List<PendingArray> values = new ArrayList<>();

        new LinearNodeMapBuilder(expanded, nodeMap, values).build();

        for (final PendingArray entry : values) {
            nodeMap.set(entry.graph, entry.subject, entry.property, entry.values.asList());
        }
        return nodeMap;
    }

    private LinearNodeMapBuilder with(final Object element) {
        return new LinearNodeMapBuilder(element, nodeMap, values);
    }

    private LinearNodeMapBuilder activeGraph(String activeGraph) {
        this.activeGraph = activeGraph;
        return this;
    }

    private LinearNodeMapBuilder activeProperty(String activeProperty) {
        this.activeProperty = activeProperty;
        return this;
    }

    private LinearNodeMapBuilder activeSubject(String activeSubject) {
        this.activeSubject = activeSubject;
        return this;
    }

    private LinearNodeMapBuilder list(List<Object> list) {
        this.list = list;
        return this;
    }

    private LinearNodeMapBuilder referencedNode(Map<String, Object> referencedNode) {
        this.referencedNode = referencedNode;
        return this;
    }

    private DistinctValues values(String graph, String subject, String property) {
        if (nodeMap.get(graph, subject, property) instanceof PendingArray existing) {
            return existing.values;
        }
        final PendingArray created = new PendingArray(graph, subject, property, new DistinctValues());
        nodeMap.set(graph, subject, property, created);
        values.add(created);
        return created.values;
    }

    private void build() throws JsonLdException {
        if (element instanceof Collection<?> items) {
            for (Object item : items) {
                if (!(item instanceof Map) && !(item instanceof Collection)) {
                    throw new IllegalStateException();
                }

                with(item)
                    .activeGraph(activeGraph)
                    .activeProperty(activeProperty)
                    .activeSubject(activeSubject)
                    .list(list)
                    .referencedNode(referencedNode)
                    .build();
            }
            return;
        }

        final Map<String, Object> elementObject = new LinkedHashMap<>();
        ((Map<?, ?>) element).forEach((key, value) -> elementObject.put((String) key, value));

        if (elementObject.containsKey(Keywords.TYPE)) {
            elementObject.put(Keywords.TYPE, JsonLdAdapter.asCollection(elementObject.get(Keywords.TYPE)).stream()
                    .map(this::relabelled)
                    .toList());
        }

        if (elementObject.containsKey(Keywords.VALUE)) {
            if (list == null) {
                values(activeGraph, activeSubject, activeProperty).addIfAbsent(element);
            } else {
                list.add(element);
            }
        } else if (elementObject.containsKey(Keywords.LIST)) {
            final List<Object> result = new ArrayList<>();

            with(elementObject.get(Keywords.LIST))
                    .activeGraph(activeGraph)
                    .activeSubject(activeSubject)
                    .activeProperty(activeProperty)
                    .referencedNode(referencedNode)
                    .list(result)
                    .build();

            final Map<String, Object> listObject = Map.of(Keywords.LIST, result);

            if (list == null) {
                values(activeGraph, activeSubject, activeProperty).append(listObject);
            } else {
                list.add(listObject);
            }
        } else if (JsonLdAdapter.isNode(element)) {
            String id = null;

            if (elementObject.containsKey(Keywords.ID)) {
                if (!(elementObject.get(Keywords.ID) instanceof String name)) {
                    return;
                }

                id = BlankNode.hasPrefix(name) ? nodeMap.createIdentifier(name) : name;
                elementObject.remove(Keywords.ID);
            } else {
                id = nodeMap.createIdentifier();
            }

            if (nodeMap.find(activeGraph, id).isEmpty()) {
                nodeMap.set(activeGraph, id, Keywords.ID, id);
            }

            if (referencedNode != null) {
                values(activeGraph, id, activeProperty).addIfAbsent(referencedNode);
            } else if (activeProperty != null) {
                final Map<String, Object> reference = Map.of(Keywords.ID, id);

                if (list == null) {
                    values(activeGraph, activeSubject, activeProperty).addIfAbsent(reference);
                } else {
                    list.add(reference);
                }
            }

            if (elementObject.containsKey(Keywords.TYPE)) {
                final DistinctValues nodeType = values(activeGraph, id, Keywords.TYPE);

                JsonLdAdapter.asCollection(elementObject.get(Keywords.TYPE)).stream()
                        .filter(Objects::nonNull)
                        .forEach(nodeType::addIfAbsent);

                elementObject.remove(Keywords.TYPE);
            }

            if (elementObject.containsKey(Keywords.INDEX)) {
                if (nodeMap.contains(activeGraph, id, Keywords.INDEX)) {
                    throw new JsonLdException(ErrorCode.CONFLICTING_INDEXES);
                }

                nodeMap.set(activeGraph, id, Keywords.INDEX, elementObject.get(Keywords.INDEX));
                elementObject.remove(Keywords.INDEX);
            }

            if (elementObject.containsKey(Keywords.REVERSE)) {
                final Map<String, Object> referenced = Map.of(Keywords.ID, id);

                for (Entry<?, ?> entry : ((Map<?, ?>) elementObject.get(Keywords.REVERSE)).entrySet()) {
                    for (Object value : (Collection<?>) entry.getValue()) {
                        with(value)
                            .activeGraph(activeGraph)
                            .referencedNode(referenced)
                            .activeProperty((String) entry.getKey())
                            .build();
                    }
                }

                elementObject.remove(Keywords.REVERSE);
            }

            if (elementObject.containsKey(Keywords.GRAPH)) {
                with(elementObject.get(Keywords.GRAPH))
                    .activeGraph(id)
                    .build();

                elementObject.remove(Keywords.GRAPH);
            }

            if (elementObject.containsKey(Keywords.INCLUDED)) {
                with(elementObject.get(Keywords.INCLUDED))
                    .activeGraph(activeGraph)
                    .build();

                elementObject.remove(Keywords.INCLUDED);
            }

            for (String property : elementObject.keySet().stream().sorted().toList()) {
                final Object value = elementObject.get(property);

                // ignore invalid expanded values - see expansion test #122
                if (!(value instanceof Map) && !(value instanceof Collection)) {
                    continue;
                }

                if (BlankNode.hasPrefix(property)) {
                    property = nodeMap.createIdentifier(property);
                }

                values(activeGraph, id, property);

                with(value)
                        .activeGraph(activeGraph)
                        .activeSubject(id)
                        .activeProperty(property)
                        .build();
            }
        }
    }

    private Object relabelled(Object type) {
        return type instanceof String name && BlankNode.hasPrefix(name) ? nodeMap.createIdentifier(name) : type;
    }
}
