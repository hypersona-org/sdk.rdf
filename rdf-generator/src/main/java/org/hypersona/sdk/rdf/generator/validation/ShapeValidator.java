package org.hypersona.sdk.rdf.generator.validation;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.hypersona.sdk.rdf.generator.LiteralDatatype;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.MinLengths;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.validation.ErrorKind;
import org.hypersona.sdk.rdf.validation.ValidationError;
import org.hypersona.sdk.rdf.validation.ValidationResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Checks RDF nodes against the {@code hsd:} shapes of a {@link ParsedOntology} at runtime,
 * with no generated Java interface.
 *
 * <p>A focus node is checked against every shape whose {@code hsd:targetClass} is one of its
 * {@code rdf:type}s, including the properties the shape inherits through {@code hsd:extends}.
 * Values of an {@code hsd:nodeShape} or {@code hsd:oneOf} property are checked against their
 * shape, using the triples that {@code data} holds for them, so load referenced documents first.
 * Errors of nested nodes carry the path {@code <property>.<nested property>}.
 */
public final class ShapeValidator {

    private final Map<String, CompiledShape> shapes;

    private ShapeValidator(Map<String, CompiledShape> shapes) {
        this.shapes = shapes;
    }

    public static ShapeValidator of(ParsedOntology ontology) {
        var shapeIndex = ontology.shapesByIri();
        var enumerations = ontology.enumerationsByIri();
        var compiled = new LinkedHashMap<String, CompiledShape>();
        for (var shape : ontology.shapes()) {
            var properties = new LinkedHashMap<String, CompiledProperty>();
            collectProperties(shape, shapeIndex, enumerations, properties, new MinLengths(), new HashSet<>());
            compiled.put(shape.getId().toString(), new CompiledShape(
                    shape.name(),
                    shape.targetClass().map(Values::iri),
                    List.copyOf(properties.values())));
        }
        return new ShapeValidator(compiled);
    }

    public ValidationResult validate(Model data, Resource focus) {
        var types = types(data, focus);
        var targeted = shapes.values().stream()
                .filter(shape -> shape.targetClass().filter(types::contains).isPresent())
                .toList();
        if (targeted.isEmpty()) {
            return ValidationResult.invalid(List.of(new ValidationError(
                    "@type", "No hsd:Shape targets an rdf:type of " + focus, ErrorKind.MISSING, null,
                    null, focus, null)));
        }
        var errors = new ArrayList<ValidationError>();
        var visited = new HashSet<Visit>();
        targeted.forEach(shape -> check(data, focus, shape, "", errors, visited));
        return errors.isEmpty() ? ValidationResult.valid() : ValidationResult.invalid(errors);
    }

    private void check(Model data, Resource node, CompiledShape shape, String prefix,
                       List<ValidationError> errors, Set<Visit> visited) {
        if (!visited.add(new Visit(node, shape))) {
            return;
        }
        for (var property : shape.properties()) {
            var values = data.filter(node, property.path(), null).objects();
            var location = new Location(prefix + property.name(), property.id(), node);
            checkCount(property, values.size(), location, errors);
            for (var value : values) {
                checkValue(data, property.kind(), value, location, errors, visited);
                checkLength(property, value, location, errors);
            }
        }
    }

    private static void checkCount(CompiledProperty property, int count, Location location,
                                   List<ValidationError> errors) {
        if (count == 0 && property.minCount() > 0) {
            errors.add(location.error(ErrorKind.MISSING, "Value is missing", null));
        } else if (count < property.minCount()) {
            errors.add(location.error(ErrorKind.CARDINALITY,
                    "Expected at least %d values, found %d".formatted(property.minCount(), count), null));
        }
        property.maxCount().filter(max -> count > max).ifPresent(max -> errors.add(location.error(
                ErrorKind.CARDINALITY, "Expected at most %d values, found %d".formatted(max, count), null)));
    }

    private void checkValue(Model data, ValueKind kind, Value value, Location location,
                            List<ValidationError> errors, Set<Visit> visited) {
        switch (kind) {
            case ValueKind.Typed(var datatype) -> checkLiteral(datatype, value, location, errors);
            case ValueKind.Member _ when !value.isIRI() ->
                    errors.add(location.error(ErrorKind.NOT_AN_IRI, "Expected a member IRI", value));
            case ValueKind.Member(var enumeration, var members) when !members.contains(value) ->
                    errors.add(location.error(ErrorKind.NOT_IN_ENUMERATION, "Not a member of " + enumeration, value));
            case ValueKind.AnyIri _ when !value.isIRI() ->
                    errors.add(location.error(ErrorKind.NOT_AN_IRI, "Expected an IRI", value));
            case ValueKind.Node _ when value.isLiteral() ->
                    errors.add(location.error(ErrorKind.NOT_AN_IRI, "Expected a node", value));
            case ValueKind.Node(var shape) ->
                    check(data, (Resource) value, shapes.get(shape), location.path() + ".", errors, visited);
            case ValueKind.OneOf _ when value.isLiteral() ->
                    errors.add(location.error(ErrorKind.NOT_AN_IRI, "Expected a node", value));
            case ValueKind.OneOf(var oneOf) -> {
                var types = types(data, (Resource) value);
                var permitted = oneOf.stream().map(shapes::get)
                        .filter(shape -> shape.targetClass().filter(types::contains).isPresent())
                        .toList();
                if (permitted.isEmpty()) {
                    errors.add(location.error(ErrorKind.INVALID_SUBPROXY, "Expected one of "
                            + oneOf.stream().map(iri -> shapes.get(iri).name()).toList(), value));
                }
                permitted.forEach(shape -> check(data, (Resource) value, shape, location.path() + ".", errors, visited));
            }
            case ValueKind.Member _, ValueKind.AnyIri _, ValueKind.Unconstrained _ -> {
                // A member of the enumeration, an IRI where any IRI will do, or an unconstrained value: accepted.
            }
        }
    }

    private static void checkLiteral(LiteralDatatype datatype, Value value, Location location,
                                     List<ValidationError> errors) {
        if (value instanceof Literal literal) {
            datatype.rejection(literal).ifPresent(rejection ->
                    errors.add(location.error(rejection.kind(), rejection.message(), value)));
        } else {
            errors.add(location.error(ErrorKind.DATATYPE, "Expected a literal of type " + datatype.iri(), value));
        }
    }

    /** Counts characters as Unicode code points, as JSON Schema does, so an emoji is one character. */
    private static void checkLength(CompiledProperty property, Value value, Location location,
                                    List<ValidationError> errors) {
        if (property.minLength().isEmpty() || !(value instanceof Literal literal)) {
            return;
        }
        var label = literal.getLabel();
        var length = label.codePointCount(0, label.length());
        property.minLength().filter(min -> length < min).ifPresent(min -> errors.add(location.error(
                ErrorKind.MIN_LENGTH, "Expected at least %d characters, found %d".formatted(min, length), value)));
    }

    private static Set<Value> types(Model data, Resource node) {
        return data.filter(node, RDF.TYPE, null).objects();
    }

    private static void collectProperties(HsdShape shape,
                                          Map<String, HsdShape> shapes,
                                          Map<String, HsdEnumeration> enumerations,
                                          Map<String, CompiledProperty> properties,
                                          MinLengths minLengths,
                                          Set<String> visited) {
        if (!visited.add(shape.getId().toString())) {
            return;
        }
        shape.extendsShape().map(shapes::get)
                .ifPresent(parent -> collectProperties(parent, shapes, enumerations, properties, minLengths,
                        visited));
        for (var property : shape.properties()) {
            property.pathIri().ifPresent(path -> properties.put(property.name(), new CompiledProperty(
                    property.name(),
                    Values.iri(property.getId().toString()),
                    Values.iri(path),
                    property.minCount().orElse(0),
                    property.maxCount().filter(max -> max > 0),
                    minLengths.add(property),
                    kind(property, shapes, enumerations))));
        }
    }

    private static ValueKind kind(HsdPropertyDef property, Map<String, HsdShape> shapes,
                                  Map<String, HsdEnumeration> enumerations) {
        if (property.isAnyValue()) {
            return new ValueKind.Unconstrained();
        }
        if (property.isUnion()) {
            var members = property.oneOfRefs().stream().filter(shapes::containsKey).toList();
            return members.isEmpty() ? new ValueKind.AnyIri() : new ValueKind.OneOf(members);
        }
        if (property.isUri()) {
            return new ValueKind.AnyIri();
        }
        if (property.isEnumeration()) {
            return property.enumerationRef().map(enumerations::get)
                    .<ValueKind>map(enumeration -> new ValueKind.Member(enumeration.name(),
                            enumeration.members().stream()
                                    .map(member -> Values.iri(member.getId().toString()))
                                    .collect(Collectors.toUnmodifiableSet())))
                    .orElseGet(ValueKind.AnyIri::new);
        }
        if (property.isNestedShape()) {
            return property.nodeShapeRef().filter(shapes::containsKey)
                    .<ValueKind>map(ValueKind.Node::new)
                    .orElseGet(ValueKind.AnyIri::new);
        }
        return property.datatype()
                .<ValueKind>map(datatype -> new ValueKind.Typed(LiteralDatatype.of(Values.iri(datatype))))
                .orElseGet(ValueKind.Unconstrained::new);
    }

    private record CompiledShape(String name, Optional<IRI> targetClass, List<CompiledProperty> properties) {}

    private record CompiledProperty(String name, IRI id, IRI path, int minCount, Optional<Integer> maxCount,
                                    Optional<Integer> minLength, ValueKind kind) {}

    private sealed interface ValueKind {
        record Typed(LiteralDatatype datatype) implements ValueKind {}
        record Member(String enumeration, Set<IRI> members) implements ValueKind {}
        record AnyIri() implements ValueKind {}
        record Node(String shape) implements ValueKind {}
        record OneOf(List<String> shapes) implements ValueKind {}
        record Unconstrained() implements ValueKind {}
    }

    private record Location(String path, IRI property, Resource focus) {
        ValidationError error(ErrorKind kind, String message, Value value) {
            return new ValidationError(path, message, kind, null, property, focus, value);
        }
    }

    private record Visit(Resource node, CompiledShape shape) {}
}
