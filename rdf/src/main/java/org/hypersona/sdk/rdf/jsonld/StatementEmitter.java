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
 * Modified by Thundr: based on com.apicatalog.jsonld.deseralization.JsonLdToRdf
 * of titanium-json-ld 1.7.0, moved to the native types of 2.0. Makes RDF4J
 * statements and leaves out the base direction.
 */
package org.hypersona.sdk.rdf.jsonld;

import com.apicatalog.jcs.Jcs;
import com.apicatalog.jsonld.flattening.NodeMap;
import com.apicatalog.jsonld.lang.JsonLdAdapter;
import com.apicatalog.jsonld.lang.Keywords;
import com.apicatalog.jsonld.lang.Terms;
import com.apicatalog.web.lang.LanguageTag;
import com.apicatalog.web.uri.BlankNode;
import com.apicatalog.web.uri.UriUtils;
import com.apicatalog.web.uri.UriValidationPolicy;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.RDF;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Makes the statements of a node map: the <a href="https://www.w3.org/TR/json-ld11-api/#deserialize-json-ld-to-rdf-algorithm">
 * Deserialize JSON-LD to RDF algorithm</a>.
 *
 * <p>Titanium has one too, {@code JsonLdToQuads}, but version 2.0.1 of it changes data that Titanium 1.7 kept: an
 * integer outside the range of a {@code long} is cut to 64 bits. This one makes the statements 1.7 made, in the same
 * order.
 */
final class StatementEmitter {

    private static final String BLANK = "_:";
    private static final ValueFactory VF = SimpleValueFactory.getInstance();

    /** From here on an integral number is written as an {@code xsd:double}. */
    private static final BigDecimal INTEGER_LIMIT = BigDecimal.ONE.movePointRight(21);

    private final NodeMap nodes;
    private final Consumer<Statement> statements;
    private final DecimalFormat doubles =
            new DecimalFormat("0.0##############E0", new DecimalFormatSymbols(Locale.ENGLISH));

    private Resource graph;

    StatementEmitter(NodeMap nodes, Consumer<Statement> statements) {
        this.nodes = nodes;
        this.statements = statements;
    }

    void emit() {
        for (String name : sorted(nodes.graphs())) {
            if (Keywords.DEFAULT.equals(name)) {
                graph = null;
            } else if (isResource(name)) {
                graph = resource(name);
            } else {
                continue;
            }
            sorted(nodes.subjects(name)).stream()
                    .filter(StatementEmitter::isResource)
                    .forEach(subject -> node(name, subject));
        }
    }

    private void node(String graphName, String id) {
        Resource subject = resource(id);
        for (String property : sorted(nodes.properties(graphName, id))) {
            if (Keywords.TYPE.equals(property)) {
                for (Object type : (Collection<?>) nodes.get(graphName, id, property)) {
                    if (type instanceof String name && isResource(name)) {
                        add(subject, RDF.TYPE, resource(name));
                    }
                }
            } else if (!Keywords.contains(property) && isAbsolute(property)) {
                IRI predicate = VF.createIRI(property);
                for (Object item : (Collection<?>) nodes.get(graphName, id, property)) {
                    object(subject, predicate, (Map<?, ?>) item);
                }
            }
        }
    }

    private void object(Resource subject, IRI predicate, Map<?, ?> item) {
        if (JsonLdAdapter.isNode(item)) {
            if (item.get(Keywords.ID) instanceof String id && isResource(id)) {
                add(subject, predicate, resource(id));
            }
        } else if (JsonLdAdapter.isList(item)) {
            list(subject, predicate, (Collection<?>) item.get(Keywords.LIST));
        } else if (JsonLdAdapter.isValueNode(item)) {
            Literal literal = literal(item);
            if (literal != null) {
                add(subject, predicate, literal);
            }
        }
    }

    private void list(Resource subject, IRI predicate, Collection<?> items) {
        if (items.isEmpty()) {
            add(subject, predicate, RDF.NIL);
            return;
        }
        // Every place gets its label before the first item is written, as an item that is a list takes labels too.
        List<Resource> places = items.stream().map(item -> resource(nodes.createIdentifier())).toList();
        add(subject, predicate, places.getFirst());
        int index = 0;
        for (Object item : items) {
            Resource place = places.get(index++);
            object(place, RDF.FIRST, (Map<?, ?>) item);
            add(place, RDF.REST, index < places.size() ? places.get(index) : RDF.NIL);
        }
    }

    /** The literal of a value object, or {@code null} when it stands for none. A base direction is left out. */
    private Literal literal(Map<?, ?> item) {
        Object value = item.get(Keywords.VALUE);
        String datatype = item.get(Keywords.TYPE) instanceof String type ? type : null;
        if (Keywords.JSON.equals(datatype)) {
            return VF.createLiteral(Jcs.canonize(JsonLdDocuments.toJson(value)), RDF.JSON);
        }
        if (datatype != null && !isAbsolute(datatype)) {
            return null;
        }
        Object language = item.get(Keywords.LANGUAGE);
        if (item.containsKey(Keywords.LANGUAGE)
                && !(language instanceof String tag && LanguageTag.isWellFormed(tag))) {
            return null;
        }
        return switch (value) {
            case Boolean truth -> typed(truth.toString(), datatype, Terms.XSD_BOOLEAN);
            case BigDecimal number -> isDouble(number, datatype)
                    ? typed(doubles.format(number), datatype, Terms.XSD_DOUBLE)
                    : typed(integral(number), datatype, Terms.XSD_INTEGER);
            case String text when language != null -> VF.createLiteral(text, (String) language);
            case String text -> typed(text, datatype, Terms.XSD_STRING);
            case null, default -> null;
        };
    }

    private static boolean isDouble(BigDecimal number, String datatype) {
        return Terms.XSD_DOUBLE.equals(datatype)
                || Terms.XSD_FLOAT.equals(datatype)
                || (number.scale() != 0 && number.doubleValue() % -1 != 0)
                || number.compareTo(INTEGER_LIMIT) >= 0;
    }

    /** The part before the decimal point. A number below one has none, and working that out can take minutes. */
    private static String integral(BigDecimal number) {
        return (long) number.precision() - number.scale() <= 0 ? "0" : number.toBigInteger().toString();
    }

    private static Literal typed(String label, String datatype, String otherwise) {
        return VF.createLiteral(label, VF.createIRI(datatype == null ? otherwise : datatype));
    }

    private void add(Resource subject, IRI predicate, Value object) {
        statements.accept(VF.createStatement(subject, predicate, object, graph));
    }

    private static List<String> sorted(Collection<String> names) {
        // A graph that holds a value without a node has it under no name, and it says nothing.
        return names.stream().filter(Objects::nonNull).sorted().toList();
    }

    private static boolean isResource(String id) {
        return BlankNode.isWellFormed(id) || isAbsolute(id);
    }

    private static boolean isAbsolute(String iri) {
        return UriUtils.isAbsoluteUri(iri, UriValidationPolicy.Full);
    }

    private static Resource resource(String id) {
        return id.startsWith(BLANK) ? VF.createBNode(id.substring(BLANK.length())) : VF.createIRI(id);
    }
}
