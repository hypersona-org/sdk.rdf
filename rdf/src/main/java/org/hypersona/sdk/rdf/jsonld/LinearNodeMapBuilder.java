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
 * of titanium-json-ld 1.7.0. Property values, @type values and @list items
 * collect in mutable lists with a hash set for the duplicate checks, keyed on
 * a canonical form that is equal exactly when the JSON values are equal, and
 * the node map receives each array once, when the build ends.
 */
package org.hypersona.sdk.rdf.jsonld;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import com.apicatalog.jsonld.JsonLdError;
import com.apicatalog.jsonld.JsonLdErrorCode;
import com.apicatalog.jsonld.flattening.NodeMap;
import com.apicatalog.jsonld.json.JsonProvider;
import com.apicatalog.jsonld.json.JsonUtils;
import com.apicatalog.jsonld.lang.BlankNode;
import com.apicatalog.jsonld.lang.Keywords;
import com.apicatalog.jsonld.lang.NodeObject;
import com.apicatalog.jsonld.lang.Utils;

import jakarta.json.JsonArray;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonStructure;
import jakarta.json.JsonValue;
import jakarta.json.JsonValue.ValueType;

final class LinearNodeMapBuilder {

    private static final Comparator<String> NULLS_FIRST = Comparator.nullsFirst(Comparator.naturalOrder());

    private static final Comparator<Key> KEY_ORDER = Comparator.comparing(Key::graph, NULLS_FIRST)
            .thenComparing(Key::subject, NULLS_FIRST)
            .thenComparing(Key::property, NULLS_FIRST);

    private record Key(String graph, String subject, String property) implements Comparable<Key> {

        @Override
        public int compareTo(Key other) {
            return KEY_ORDER.compare(this, other);
        }
    }

    private static final class Values {

        private static final int SCAN_LIMIT = 16;

        private final List<JsonValue> items = new ArrayList<>();
        private Set<String> seen;

        void addIfAbsent(JsonValue value) {
            if (seen == null) {
                if (!items.contains(value)) {
                    append(value);
                }
            } else if (seen.add(equalityKey(value))) {
                items.add(value);
            }
        }

        void append(JsonValue value) {
            items.add(value);
            if (seen != null) {
                seen.add(equalityKey(value));
            } else if (items.size() > SCAN_LIMIT) {
                seen = new HashSet<>();
                items.forEach(item -> seen.add(equalityKey(item)));
            }
        }
    }

    // Equal JsonValues map to equal keys: object keys sorted as Map.equals ignores their order,
    // numbers as BigDecimal text as JsonNumber.equals compares BigDecimals. Strings carry their
    // length so the key parses one way. String keys keep colliding HashSet bins treeified.
    private static String equalityKey(JsonValue value) {
        final StringBuilder key = new StringBuilder();
        appendEqualityKey(value, key);
        return key.toString();
    }

    private static void appendEqualityKey(JsonValue value, StringBuilder key) {
        switch (value.getValueType()) {
            case OBJECT -> {
                final JsonObject object = value.asJsonObject();
                final String[] names = object.keySet().toArray(String[]::new);
                Arrays.sort(names);
                key.append('{');
                for (final String name : names) {
                    appendString(name, key);
                    appendEqualityKey(object.get(name), key);
                }
                key.append('}');
            }
            case ARRAY -> {
                key.append('[');
                value.asJsonArray().forEach(item -> appendEqualityKey(item, key));
                key.append(']');
            }
            case STRING -> appendString(((JsonString) value).getString(), key);
            case NUMBER -> key.append('n').append(((JsonNumber) value).bigDecimalValue()).append(';');
            case TRUE -> key.append('T');
            case FALSE -> key.append('F');
            case NULL -> key.append('N');
        }
    }

    private static void appendString(String string, StringBuilder key) {
        key.append(string.length()).append('"').append(string);
    }

    private final JsonStructure element;
    private final NodeMap nodeMap;
    private final Map<Key, Values> values;

    private String activeGraph;
    private String activeSubject;
    private String activeProperty;
    private Map<String, JsonValue> referencedNode;
    private List<JsonValue> list;

    private LinearNodeMapBuilder(final JsonStructure element, final NodeMap nodeMap, final Map<Key, Values> values) {
        this.element = element;
        this.nodeMap = nodeMap;
        this.values = values;

        this.activeGraph = Keywords.DEFAULT;
        this.activeSubject = null;
        this.activeProperty = null;
        this.list = null;
        this.referencedNode = null;
    }

    static NodeMap build(final JsonArray expanded) throws JsonLdError {
        final NodeMap nodeMap = new NodeMap();
        final Map<Key, Values> values = new HashMap<>();

        new LinearNodeMapBuilder(expanded, nodeMap, values).build();

        for (final Map.Entry<Key, Values> entry : values.entrySet()) {
            nodeMap.set(entry.getKey().graph(), entry.getKey().subject(), entry.getKey().property(), toJsonArray(entry.getValue().items));
        }
        return nodeMap;
    }

    private LinearNodeMapBuilder with(final JsonStructure element) {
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

    private LinearNodeMapBuilder list(List<JsonValue> list) {
        this.list = list;
        return this;
    }

    private LinearNodeMapBuilder referencedNode(Map<String, JsonValue> referencedNode) {
        this.referencedNode = referencedNode;
        return this;
    }

    private void addEntry(String graph, String subject, String property) {
        if (!nodeMap.contains(graph, subject, property)) {
            nodeMap.set(graph, subject, property, JsonValue.EMPTY_JSON_ARRAY);
        }
    }

    private Values values(String graph, String subject, String property) {
        addEntry(graph, subject, property);
        return values.computeIfAbsent(new Key(graph, subject, property), key -> new Values());
    }

    private static JsonArray toJsonArray(List<JsonValue> items) {
        final JsonArrayBuilder array = JsonProvider.instance().createArrayBuilder();
        items.forEach(array::add);
        return array.build();
    }

    private void build() throws JsonLdError {
        if (JsonUtils.isArray(element)) {
            for (JsonValue item : element.asJsonArray()) {
                JsonStructure itemValue;

                if (JsonUtils.isObject(item)) {
                    itemValue = item.asJsonObject();
                } else if (JsonUtils.isArray(item)) {
                    itemValue = item.asJsonArray();
                } else {
                    throw new IllegalStateException();
                }

                with(itemValue)
                    .activeGraph(activeGraph)
                    .activeProperty(activeProperty)
                    .activeSubject(activeSubject)
                    .list(list)
                    .referencedNode(referencedNode)
                    .build();
            }
            return;
        }

        final Map<String, JsonValue> elementObject = new LinkedHashMap<>(element.asJsonObject());

        if (elementObject.containsKey(Keywords.TYPE)) {
            final JsonArrayBuilder types = JsonProvider.instance().createArrayBuilder();

            JsonUtils.toStream(elementObject.get(Keywords.TYPE))
                    .map(item -> JsonUtils.isString(item) && BlankNode.hasPrefix(((JsonString)item).getString())
                                    ? JsonProvider.instance().createValue(nodeMap.createIdentifier(((JsonString)item).getString()))
                                    : item
                            )
                    .forEach(types::add);

            elementObject.put(Keywords.TYPE, types.build());
        }

        if (elementObject.containsKey(Keywords.VALUE)) {
            if (list == null) {
                if (nodeMap.contains(activeGraph, activeSubject, activeProperty)) {
                    values(activeGraph, activeSubject, activeProperty).addIfAbsent(element);
                } else {
                    values(activeGraph, activeSubject, activeProperty).append(JsonUtils.toJsonObject(elementObject));
                }
            } else {
                list.add(element);
            }
        } else if (elementObject.containsKey(Keywords.LIST)) {
            final List<JsonValue> result = new ArrayList<>();

            with((JsonStructure)elementObject.get(Keywords.LIST))
                    .activeGraph(activeGraph)
                    .activeSubject(activeSubject)
                    .activeProperty(activeProperty)
                    .referencedNode(referencedNode)
                    .list(result)
                    .build();

            final JsonObject listObject = JsonProvider.instance().createObjectBuilder().add(Keywords.LIST, toJsonArray(result)).build();

            if (list == null) {
                values(activeGraph, activeSubject, activeProperty).append(listObject);
            } else {
                list.add(listObject);
            }
        } else if (NodeObject.isNodeObject(element)) {
            String id = null;

            if (elementObject.containsKey(Keywords.ID)) {
                final JsonValue idValue = elementObject.get(Keywords.ID);

                if (JsonUtils.isNull(idValue) || JsonUtils.isNotString(idValue)) {
                    return;
                }

                id = ((JsonString)idValue).getString();

                if (BlankNode.hasPrefix(id)) {
                    id = nodeMap.createIdentifier(id);
                }
                elementObject.remove(Keywords.ID);
            } else {
                id = nodeMap.createIdentifier();
            }

            if (id != null && !nodeMap.contains(activeGraph, id)) {
                nodeMap.set(activeGraph, id, Keywords.ID, JsonProvider.instance().createValue(id));
            }

            if (referencedNode != null) {
                values(activeGraph, id, activeProperty).addIfAbsent(JsonUtils.toJsonObject(referencedNode));
            } else if (activeProperty != null) {
                final JsonObject reference = JsonProvider.instance().createObjectBuilder().add(Keywords.ID, id).build();

                if (list == null) {
                    values(activeGraph, activeSubject, activeProperty).addIfAbsent(reference);
                } else {
                    list.add(reference);
                }
            }

            if (elementObject.containsKey(Keywords.TYPE)) {
                final Values nodeType = values(activeGraph, id, Keywords.TYPE);

                JsonUtils.toStream(elementObject.get(Keywords.TYPE)).filter(JsonUtils::isNotNull).forEach(nodeType::addIfAbsent);

                elementObject.remove(Keywords.TYPE);
            }

            if (elementObject.containsKey(Keywords.INDEX)) {
                if (nodeMap.contains(activeGraph, id, Keywords.INDEX)) {
                    throw new JsonLdError(JsonLdErrorCode.CONFLICTING_INDEXES);
                }

                nodeMap.set(activeGraph, id, Keywords.INDEX, elementObject.get(Keywords.INDEX));
                elementObject.remove(Keywords.INDEX);
            }

            if (elementObject.containsKey(Keywords.REVERSE)) {
                Map<String, JsonValue> referenced = new LinkedHashMap<>();
                referenced.put(Keywords.ID, JsonProvider.instance().createValue(id));

                JsonValue reverseMap = elementObject.get(Keywords.REVERSE);

                for (Entry<String, JsonValue> entry : reverseMap.asJsonObject().entrySet()) {
                    for (JsonValue value : entry.getValue().asJsonArray()) {
                        with((JsonStructure)value)
                            .activeGraph(activeGraph)
                            .referencedNode(referenced)
                            .activeProperty(entry.getKey())
                            .build();
                    }
                }

                elementObject.remove(Keywords.REVERSE);
            }

            if (elementObject.containsKey(Keywords.GRAPH)) {
                with((JsonStructure)elementObject.get(Keywords.GRAPH))
                    .activeGraph(id)
                    .build();

                elementObject.remove(Keywords.GRAPH);
            }

            if (elementObject.containsKey(Keywords.INCLUDED)) {
                with((JsonStructure)elementObject.get(Keywords.INCLUDED))
                    .activeGraph(activeGraph)
                    .build();

                elementObject.remove(Keywords.INCLUDED);
            }

            for (String property : Utils.index(elementObject.keySet(), true)) {
                final JsonValue value = elementObject.get(property);

                // ignore invalid expanded values - see expansion test #122
                if (value == null || !ValueType.ARRAY.equals(value.getValueType()) && !ValueType.OBJECT.equals(value.getValueType())) {
                    continue;
                }

                if (BlankNode.hasPrefix(property)) {
                    property = nodeMap.createIdentifier(property);
                }

                addEntry(activeGraph, id, property);

                with((JsonStructure)value)
                        .activeGraph(activeGraph)
                        .activeSubject(id)
                        .activeProperty(property)
                        .build();
            }
        }
    }
}
