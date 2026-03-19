package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.model.*;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * Parses RDF ontology files containing {@code hsd:Shape}, {@code hsd:Property},
 * and {@code hsd:Enumeration} definitions into a {@link DomainModel}.
 */
public class OntologyParser {

    private static final ValueFactory VF = SimpleValueFactory.getInstance();

    private static final IRI RDF_TYPE = VF.createIRI(HsdVocabulary.RDF_TYPE);
    private static final IRI SHAPE_TYPE = VF.createIRI(HsdVocabulary.SHAPE);
    private static final IRI PROPERTY_TYPE = VF.createIRI(HsdVocabulary.PROPERTY_CLASS);
    private static final IRI ENUM_TYPE = VF.createIRI(HsdVocabulary.ENUMERATION);
    private static final IRI TARGET_CLASS = VF.createIRI(HsdVocabulary.TARGET_CLASS);
    private static final IRI PROPERTY = VF.createIRI(HsdVocabulary.PROPERTY);
    private static final IRI JSON_LD_CONTEXT = VF.createIRI(HsdVocabulary.JSON_LD_CONTEXT);
    private static final IRI EXTENDS = VF.createIRI(HsdVocabulary.EXTENDS);
    private static final IRI NAME = VF.createIRI(HsdVocabulary.NAME);
    private static final IRI RDFS_LABEL = VF.createIRI(HsdVocabulary.RDFS_LABEL);
    private static final IRI PATH = VF.createIRI(HsdVocabulary.PATH);
    private static final IRI DATATYPE = VF.createIRI(HsdVocabulary.DATATYPE);
    private static final IRI NODE_SHAPE = VF.createIRI(HsdVocabulary.NODE_SHAPE);
    private static final IRI ENUMERATION_REF = VF.createIRI(HsdVocabulary.ENUMERATION_REF);
    private static final IRI URI_PROP = VF.createIRI(HsdVocabulary.URI);
    private static final IRI MIN_COUNT = VF.createIRI(HsdVocabulary.MIN_COUNT);
    private static final IRI MAX_COUNT = VF.createIRI(HsdVocabulary.MAX_COUNT);
    private static final IRI MEMBER = VF.createIRI(HsdVocabulary.MEMBER);

    /**
     * Parses a single ontology file into a {@link DomainModel}.
     */
    public DomainModel parse(Path file) throws IOException {
        var format = Rio.getParserFormatForFileName(file.getFileName().toString())
                .orElseThrow(() -> new IllegalArgumentException("Unsupported RDF format: " + file));

        try (InputStream in = Files.newInputStream(file)) {
            return parse(in, format, file.toUri().toString());
        }
    }

    /**
     * Parses an input stream in the given RDF format into a {@link DomainModel}.
     */
    public DomainModel parse(InputStream in, RDFFormat format, String baseUri) throws IOException {
        var model = Rio.parse(in, baseUri, format);
        return extractDomainModel(model);
    }

    /**
     * Parses multiple ontology files and merges them into a single {@link DomainModel}.
     */
    public DomainModel parseAll(List<Path> files) throws IOException {
        var allShapes = new ArrayList<ShapeDefinition>();
        var allEnums = new ArrayList<EnumerationDefinition>();

        for (var file : files) {
            var dm = parse(file);
            allShapes.addAll(dm.shapes());
            allEnums.addAll(dm.enumerations());
        }

        return new DomainModel(List.copyOf(allShapes), List.copyOf(allEnums));
    }

    DomainModel extractDomainModel(Model model) {
        var shapes = extractShapes(model);
        var enumerations = extractEnumerations(model);
        return new DomainModel(shapes, enumerations);
    }

    private List<ShapeDefinition> extractShapes(Model model) {
        return subjectsOfType(model, SHAPE_TYPE)
                .map(shapeRes -> extractShape(model, shapeRes))
                .toList();
    }

    private ShapeDefinition extractShape(Model model, Resource shapeRes) {
        var name = resolveName(model, shapeRes);
        var targetClass = optionalIriObject(model, shapeRes, TARGET_CLASS);
        var jsonLdContexts = model.filter(shapeRes, JSON_LD_CONTEXT, null).objects().stream()
                .map(Value::stringValue)
                .toList();
        var extendsRef = optionalIriObject(model, shapeRes, EXTENDS);
        var properties = model.filter(shapeRes, PROPERTY, null).objects().stream()
                .filter(Resource.class::isInstance)
                .map(Resource.class::cast)
                .map(propRes -> extractProperty(model, propRes))
                .toList();

        return new ShapeDefinition(
                shapeRes.stringValue(), name, targetClass,
                jsonLdContexts, extendsRef, properties);
    }

    private PropertyDefinition extractProperty(Model model, Resource propRes) {
        var name = resolveName(model, propRes);
        var pathIri = optionalIriObject(model, propRes, PATH);
        var datatype = optionalIriObject(model, propRes, DATATYPE);
        var nodeShapeRef = optionalIriObject(model, propRes, NODE_SHAPE);
        var enumerationRef = optionalIriObject(model, propRes, ENUMERATION_REF);
        var isUri = optionalBooleanObject(model, propRes, URI_PROP);
        var minCount = optionalIntObject(model, propRes, MIN_COUNT, 0);
        var maxCount = optionalIntObject(model, propRes, MAX_COUNT, 1);

        return new PropertyDefinition(
                name, pathIri, datatype, nodeShapeRef, enumerationRef,
                isUri, minCount, maxCount);
    }

    private List<EnumerationDefinition> extractEnumerations(Model model) {
        return subjectsOfType(model, ENUM_TYPE)
                .map(enumRes -> extractEnumeration(model, enumRes))
                .toList();
    }

    private EnumerationDefinition extractEnumeration(Model model, Resource enumRes) {
        var name = resolveName(model, enumRes);
        var members = model.filter(enumRes, MEMBER, null).objects().stream()
                .filter(Resource.class::isInstance)
                .map(Resource.class::cast)
                .map(memberRes -> new EnumerationDefinition.Member(
                        memberRes.stringValue(), resolveName(model, memberRes)))
                .toList();

        return new EnumerationDefinition(enumRes.stringValue(), name, members);
    }

    /**
     * Resolves the name for a resource: hsd:name takes priority, then rdfs:label.
     */
    private String resolveName(Model model, Resource res) {
        return optionalStringObject(model, res, NAME)
                .or(() -> optionalStringObject(model, res, RDFS_LABEL))
                .orElseGet(() -> fallbackName(res));
    }

    private String fallbackName(Resource res) {
        var iri = res.stringValue();
        var hash = iri.lastIndexOf('#');
        if (hash >= 0 && hash < iri.length() - 1) return iri.substring(hash + 1);
        var slash = iri.lastIndexOf('/');
        if (slash >= 0 && slash < iri.length() - 1) return iri.substring(slash + 1);
        return iri;
    }

    private Stream<Resource> subjectsOfType(Model model, IRI type) {
        return model.filter(null, RDF_TYPE, type).subjects().stream();
    }

    private String optionalIriObject(Model model, Resource subj, IRI pred) {
        return model.filter(subj, pred, null).objects().stream()
                .findFirst()
                .map(Value::stringValue)
                .orElse(null);
    }

    private Optional<String> optionalStringObject(Model model, Resource subj, IRI pred) {
        return model.filter(subj, pred, null).objects().stream()
                .findFirst()
                .map(Value::stringValue);
    }

    private boolean optionalBooleanObject(Model model, Resource subj, IRI pred) {
        return model.filter(subj, pred, null).objects().stream()
                .findFirst()
                .map(v -> Boolean.parseBoolean(v.stringValue()))
                .orElse(false);
    }

    private int optionalIntObject(Model model, Resource subj, IRI pred, int defaultValue) {
        return model.filter(subj, pred, null).objects().stream()
                .findFirst()
                .map(v -> Integer.parseInt(v.stringValue()))
                .orElse(defaultValue);
    }
}
