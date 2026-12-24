package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.eclipse.rdf4j.model.vocabulary.SHACL;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.eclipse.rdf4j.rio.helpers.BasicWriterSettings;
import org.eclipse.rdf4j.rio.WriterConfig;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.MinLengths;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.io.IOException;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Maps {@code hsd:} shapes to SHACL (THU-896), so any RDF tool can check data against a Hypersona shape.
 *
 * <p>Each {@code hsd:Shape} becomes a {@code sh:NodeShape} with the shape's own IRI, its {@code sh:targetClass} and one
 * {@code sh:property} per property, inherited ones included (a child's property replaces a parent's of the same name,
 * as in {@link org.hypersona.sdk.rdf.generator.validation.ShapeValidator}). A property shape says what
 * {@code ShapeValidator} checks: {@code sh:minCount} and {@code sh:maxCount}, {@code sh:datatype} with the pattern
 * and bounds of its {@link LiteralDatatype} row, {@code sh:in} for an enumeration, {@code sh:node} for a nested shape,
 * {@code sh:or} of {@code sh:class} and {@code sh:node} for {@code hsd:oneOf}, and {@code sh:nodeKind sh:IRI} for a
 * link. {@code hsd:minLength} becomes {@code sh:minLength}. {@code hsd:class} is not mapped to {@code sh:class}: the
 * linked resource usually lives in another document, and Hypersona does not check it on write.
 *
 * <p>Two rules of {@code ShapeValidator} have no SHACL form and are left out: that an {@code rdf:JSON} literal holds
 * one JSON value, and that a node no shape targets is an error ({@code MISSING}).
 */
public class ShaclGenerator {

    /** The suffix of the file {@link #generate} writes for one shape. */
    public static final String FILE_SUFFIX = ".shacl.ttl";

    /** The file {@link #generate} writes with every shape. */
    public static final String ALL_SHAPES_FILE = "shapes" + FILE_SUFFIX;

    private static final String SIGNED_INTEGER = "^[+-]?[0-9]+$";
    private static final String BOOLEAN = "^(true|false)$";

    /** Returns one graph with a node shape for every shape of {@code ontology}. */
    public Model shapes(ParsedOntology ontology) {
        var index = ShapeIndex.of(ontology);
        var model = newModel();
        for (var shape : ontology.shapes()) {
            addNodeShape(shape, index, model);
        }
        return model;
    }

    /**
     * Returns one graph per shape, keyed by the shape's IRI. Each graph holds the shape and every shape it reaches
     * through {@code hsd:nodeShape} or {@code hsd:oneOf}, so it stands alone.
     */
    public Map<IRI, Model> shapesByShape(ParsedOntology ontology) {
        var index = ShapeIndex.of(ontology);
        // A shape is written once, and its statements are copied into the graph of every shape that reaches it.
        var written = new HashMap<String, Model>();
        index.shapes().forEach((iri, shape) -> {
            var own = new LinkedHashModel();
            addNodeShape(shape, index, own);
            written.put(iri, own);
        });
        var result = new LinkedHashMap<IRI, Model>();
        for (var shape : ontology.shapes()) {
            var model = newModel();
            for (var reached : index.reached(shape)) {
                model.addAll(written.get(reached));
            }
            result.put(Values.iri(shape.getId().toString()), model);
        }
        return result;
    }

    /**
     * Writes {@code <Name>.shacl.ttl} for every shape, as {@link #shapesByShape} returns it, and
     * {@code shapes.shacl.ttl} with all of them. Every name is checked before anything is written: a shape name
     * that is no plain file name, or two shapes that would write the same file, is refused. Names are compared
     * ignoring case, because macOS and Windows file systems do: {@code Note} and {@code note} would overwrite each
     * other there, and {@code Shapes} would overwrite {@code shapes.shacl.ttl}.
     *
     * @return the files written
     */
    public List<Path> generate(ParsedOntology ontology, Path outputDir) throws IOException {
        var files = new LinkedHashMap<Path, HsdShape>();
        var byFolded = new HashMap<String, HsdShape>();
        var directory = outputDir.normalize();
        for (var shape : ontology.shapes()) {
            var file = directory.resolve(shape.name() + FILE_SUFFIX).normalize();
            var folded = file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (!directory.equals(file.getParent()) || folded.equals(ALL_SHAPES_FILE)) {
                throw new IllegalArgumentException("Shape name '" + shape.name() + "' is not a plain file name");
            }
            var other = byFolded.putIfAbsent(folded, shape);
            if (other != null) {
                throw new IllegalArgumentException("Shapes " + other.getId() + " and " + shape.getId()
                        + " would both write " + file.getFileName() + ", ignoring case");
            }
            files.put(file, shape);
        }
        Files.createDirectories(directory);
        var written = new ArrayList<Path>();
        var byShape = shapesByShape(ontology);
        for (var entry : files.entrySet()) {
            var shapeIri = Values.iri(entry.getValue().getId().toString());
            Files.writeString(entry.getKey(), turtle(byShape.get(shapeIri)), StandardCharsets.UTF_8);
            written.add(entry.getKey());
        }
        var all = directory.resolve(ALL_SHAPES_FILE);
        Files.writeString(all, turtle(shapes(ontology)), StandardCharsets.UTF_8);
        written.add(all);
        return written;
    }

    /** Writes {@code model} as Turtle, with blank nodes inline. */
    public static String turtle(Model model) {
        var out = new StringWriter();
        var config = new WriterConfig();
        config.set(BasicWriterSettings.PRETTY_PRINT, true);
        config.set(BasicWriterSettings.INLINE_BLANK_NODES, true);
        Rio.write(model, out, RDFFormat.TURTLE, config);
        return out.toString();
    }

    private static Model newModel() {
        var model = new LinkedHashModel();
        model.setNamespace(SHACL.NS);
        model.setNamespace(RDF.NS);
        model.setNamespace(XSD.NS);
        model.setNamespace(RDFS.NS);
        return model;
    }

    private static void addNodeShape(HsdShape shape, ShapeIndex index, Model model) {
        var node = Values.iri(shape.getId().toString());
        model.add(node, RDF.TYPE, SHACL.NODE_SHAPE);
        model.add(node, RDFS.LABEL, Values.literal(shape.name()));
        shape.targetClass().ifPresent(target -> model.add(node, SHACL.TARGET_CLASS, Values.iri(target)));
        for (var bound : index.properties(shape)) {
            var propertyShape = Values.bnode();
            model.add(node, SHACL.PROPERTY, propertyShape);
            addPropertyShape(bound.property(), propertyShape, shape, index, model);
            bound.minLength().ifPresent(min -> addMinLength(bound.property(), min, propertyShape, model));
        }
    }

    private static void addPropertyShape(HsdPropertyDef property, Resource node, HsdShape owner,
                                         ShapeIndex index, Model model) {
        model.add(node, SHACL.PATH, Values.iri(property.pathIri().orElseThrow()));
        model.add(node, SHACL.NAME, Values.literal(property.name()));
        property.minCount().filter(min -> min > 0)
                .ifPresent(min -> model.add(node, SHACL.MIN_COUNT, Values.literal(BigInteger.valueOf(min))));
        var noValueFits = !addValueConstraints(property, node, owner, index, model);
        if (noValueFits) {
            model.add(node, SHACL.MAX_COUNT, Values.literal(BigInteger.ZERO));
        } else {
            property.maxCount().filter(max -> max > 0)
                    .ifPresent(max -> model.add(node, SHACL.MAX_COUNT, Values.literal(BigInteger.valueOf(max))));
        }
    }

    /**
     * SHACL counts the characters of an IRI too, and lets no blank node meet {@code sh:minLength}. So a property that
     * takes both nodes and literals asks for a node or the length, and one that takes nodes only asks nothing.
     */
    private static void addMinLength(HsdPropertyDef property, int minLength, Resource node, Model model) {
        if (!property.takesLiterals()) {
            return;
        }
        var length = Values.literal(BigInteger.valueOf(minLength));
        if (!property.isAnyValue() && property.isLiteral()) {
            model.add(node, SHACL.MIN_LENGTH, length);
            return;
        }
        var anyNode = Values.bnode();
        model.add(anyNode, SHACL.NODE_KIND_PROP, SHACL.BLANK_NODE_OR_IRI);
        var longEnough = Values.bnode();
        model.add(longEnough, SHACL.MIN_LENGTH, length);
        addList(node, SHACL.OR, List.of(anyNode, longEnough), model);
    }

    /** Adds what a value must be, in the order {@code ShapeValidator} decides it. False when no value can fit. */
    private static boolean addValueConstraints(HsdPropertyDef property, Resource node, HsdShape owner,
                                               ShapeIndex index, Model model) {
        if (property.isAnyValue()) {
            return true;
        }
        if (property.isUnion()) {
            return addUnion(property, node, owner, index, model);
        }
        if (property.isUri()) {
            model.add(node, SHACL.NODE_KIND_PROP, SHACL.IRI);
            return true;
        }
        if (property.isEnumeration()) {
            return addEnumeration(property, node, index.enumerations(), model);
        }
        if (property.isNestedShape()) {
            addNested(property, node, owner, index, model);
            return true;
        }
        property.datatype().ifPresent(datatype ->
                addDatatype(LiteralDatatype.of(Values.iri(datatype)), node, model));
        return true;
    }

    private static boolean addUnion(HsdPropertyDef property, Resource node, HsdShape owner,
                                    ShapeIndex index, Model model) {
        var members = property.oneOfRefs().stream().map(index::shape).flatMap(Optional::stream).toList();
        if (members.isEmpty()) {
            model.add(node, SHACL.NODE_KIND_PROP, SHACL.IRI);
            return true;
        }
        var typed = members.stream().filter(shape -> shape.targetClass().isPresent()).toList();
        if (typed.isEmpty()) {
            return false;
        }
        model.add(node, SHACL.NODE_KIND_PROP, SHACL.BLANK_NODE_OR_IRI);
        var alternatives = new ArrayList<Value>();
        for (var member : typed) {
            var alternative = Values.bnode();
            model.add(alternative, SHACL.CLASS, Values.iri(member.targetClass().orElseThrow()));
            if (!index.leadsBack(member, owner)) {
                model.add(alternative, SHACL.NODE, Values.iri(member.getId().toString()));
            }
            alternatives.add(alternative);
        }
        addList(node, SHACL.OR, alternatives, model);
        return true;
    }

    private static boolean addEnumeration(HsdPropertyDef property, Resource node,
                                          Map<String, HsdEnumeration> enumerations, Model model) {
        var enumeration = property.enumerationRef().map(enumerations::get);
        if (enumeration.isEmpty()) {
            model.add(node, SHACL.NODE_KIND_PROP, SHACL.IRI);
            return true;
        }
        var members = enumeration.get().members().stream()
                .<Value>map(member -> Values.iri(member.getId().toString()))
                .toList();
        if (members.isEmpty()) {
            return false;
        }
        addList(node, SHACL.IN, members, model);
        return true;
    }

    private static void addNested(HsdPropertyDef property, Resource node, HsdShape owner,
                                  ShapeIndex index, Model model) {
        var nested = property.nodeShapeRef().flatMap(index::shape);
        if (nested.isEmpty()) {
            model.add(node, SHACL.NODE_KIND_PROP, SHACL.IRI);
            return;
        }
        model.add(node, SHACL.NODE_KIND_PROP, SHACL.BLANK_NODE_OR_IRI);
        if (!index.leadsBack(nested.get(), owner)) {
            model.add(node, SHACL.NODE, Values.iri(nested.get().getId().toString()));
        }
    }

    private static void addDatatype(LiteralDatatype row, Resource node, Model model) {
        var accepted = row.accepted().stream().sorted(Comparator.comparing(IRI::stringValue)).toList();
        if (accepted.size() == 1) {
            model.add(node, SHACL.DATATYPE, accepted.getFirst());
        } else {
            var alternatives = new ArrayList<Value>();
            for (var datatype : accepted) {
                var alternative = Values.bnode();
                model.add(alternative, SHACL.DATATYPE, datatype);
                alternatives.add(alternative);
            }
            addList(node, SHACL.OR, alternatives, model);
        }
        switch (row.json()) {
            case BOOLEAN -> model.add(node, SHACL.PATTERN, Values.literal(BOOLEAN));
            case INTEGER -> {
                model.add(node, SHACL.PATTERN, Values.literal(SIGNED_INTEGER));
                addBounds(row.minimum(), row.maximum(), node, model);
            }
            case NUMBER -> {
                model.add(node, SHACL.MIN_INCLUSIVE, Values.literal(-Double.MAX_VALUE));
                model.add(node, SHACL.MAX_INCLUSIVE, Values.literal(Double.MAX_VALUE));
            }
            case LEXICAL, LEXICAL_INTEGER -> {
                row.pattern().ifPresent(pattern -> model.add(node, SHACL.PATTERN, Values.literal(pattern)));
                addBounds(row.minimum(), row.maximum(), node, model);
            }
            case TEXT, TAGGED_TEXT, JSON -> {
                // The datatype is all SHACL can say: rdf:JSON's "one JSON value" has no SHACL form.
            }
        }
    }

    private static void addBounds(Optional<BigInteger> minimum, Optional<BigInteger> maximum, Resource node,
                                  Model model) {
        minimum.ifPresent(min -> model.add(node, SHACL.MIN_INCLUSIVE, Values.literal(min)));
        maximum.ifPresent(max -> model.add(node, SHACL.MAX_INCLUSIVE, Values.literal(max)));
    }

    private static void addList(Resource node, IRI predicate, List<Value> values, Model model) {
        Resource rest = RDF.NIL;
        for (var i = values.size() - 1; i >= 0; i--) {
            var cell = Values.bnode();
            model.add(cell, RDF.FIRST, values.get(i));
            model.add(cell, RDF.REST, rest);
            rest = cell;
        }
        model.add(node, predicate, rest);
    }

    /** A property of a shape with the {@code hsd:minLength} that holds for it there, inherited ones included. */
    private record BoundProperty(HsdPropertyDef property, Optional<Integer> minLength) {}

    /**
     * The shapes, their properties with the inherited ones, and which shapes each one reaches through
     * {@code hsd:nodeShape} or {@code hsd:oneOf}, worked out once for the whole ontology.
     */
    private record ShapeIndex(Map<String, HsdShape> shapes, Map<String, HsdEnumeration> enumerations,
                              Map<String, List<BoundProperty>> properties, Map<String, Set<String>> reached) {

        static ShapeIndex of(ParsedOntology ontology) {
            var shapes = ontology.shapesByIri();
            var properties = new HashMap<String, List<BoundProperty>>();
            var links = new HashMap<String, Set<String>>();
            shapes.forEach((iri, shape) -> {
                var own = withInherited(shape, shapes);
                properties.put(iri, own);
                links.put(iri, links(own, shapes));
            });
            var reached = new HashMap<String, Set<String>>();
            shapes.keySet().forEach(iri -> reached.put(iri, reached(iri, links)));
            return new ShapeIndex(shapes, ontology.enumerationsByIri(), properties, reached);
        }

        Optional<HsdShape> shape(String iri) {
            return Optional.ofNullable(shapes.get(iri));
        }

        List<BoundProperty> properties(HsdShape shape) {
            return properties.get(shape.getId().toString());
        }

        /** The IRIs of {@code shape} and every shape it reaches, nearest first. */
        Set<String> reached(HsdShape shape) {
            return reached.get(shape.getId().toString());
        }

        /**
         * Whether {@code target} reaches {@code owner} again. SHACL leaves recursive shapes undefined (section
         * 3.4.3) and engines such as RDF4J's fail on them, so such a reference keeps its node kind and class but no
         * {@code sh:node}.
         */
        boolean leadsBack(HsdShape target, HsdShape owner) {
            return reached(target).contains(owner.getId().toString());
        }

        private static List<BoundProperty> withInherited(HsdShape shape, Map<String, HsdShape> shapes) {
            var properties = new LinkedHashMap<String, BoundProperty>();
            collect(shape, shapes, properties, new MinLengths(), new HashSet<>());
            return List.copyOf(properties.values());
        }

        private static void collect(HsdShape shape, Map<String, HsdShape> shapes,
                                    Map<String, BoundProperty> properties, MinLengths minLengths,
                                    Set<String> visited) {
            if (!visited.add(shape.getId().toString())) {
                return;
            }
            shape.extendsShape().map(shapes::get)
                    .ifPresent(parent -> collect(parent, shapes, properties, minLengths, visited));
            for (var property : shape.properties()) {
                if (property.pathIri().isPresent()) {
                    properties.put(property.name(), new BoundProperty(property, minLengths.add(property)));
                }
            }
        }

        private static Set<String> links(List<BoundProperty> properties, Map<String, HsdShape> shapes) {
            var links = new LinkedHashSet<String>();
            for (var bound : properties) {
                var property = bound.property();
                if (!property.isAnyValue()) {
                    links.addAll(property.oneOfRefs());
                    property.nodeShapeRef().ifPresent(links::add);
                }
            }
            links.retainAll(shapes.keySet());
            return links;
        }

        private static Set<String> reached(String start, Map<String, Set<String>> links) {
            var reached = new LinkedHashSet<String>();
            var queue = new ArrayDeque<String>();
            queue.add(start);
            while (!queue.isEmpty()) {
                var iri = queue.poll();
                if (reached.add(iri)) {
                    queue.addAll(links.get(iri));
                }
            }
            return reached;
        }
    }
}
