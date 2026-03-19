package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.model.*;
import org.hypersona.sdk.rdf.generator.ontology.*;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.reader.RdfReader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Parses RDF ontology files containing {@code hsd:Shape}, {@code hsd:Property},
 * and {@code hsd:Enumeration} definitions into a {@link DomainModel}.
 * <p>
 * Uses the core {@link RdfReader} proxy binding to read ontology resources
 * through {@code @Rdf}-annotated interfaces.
 */
public class OntologyParser {

    private static final ValueFactory VF = SimpleValueFactory.getInstance();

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
        return findSubjects(model, HsdVocabulary.SHAPE).stream()
                .map(subject -> new RdfReader(model, subject).as(HsdShape.class))
                .map(this::toShapeDefinition)
                .toList();
    }

    private List<EnumerationDefinition> extractEnumerations(Model model) {
        return findSubjects(model, HsdVocabulary.ENUMERATION).stream()
                .map(subject -> new RdfReader(model, subject).as(HsdEnumeration.class))
                .map(this::toEnumerationDefinition)
                .toList();
    }

    private Set<Resource> findSubjects(Model model, String typeIri) {
        return model.filter(null, VF.createIRI(HsdVocabulary.RDF_TYPE), VF.createIRI(typeIri))
                .subjects();
    }

    private ShapeDefinition toShapeDefinition(HsdShape shape) {
        return new ShapeDefinition(
                shape.getId(),
                resolveName(shape),
                shape.targetClass().orElse(null),
                shape.jsonLdContexts(),
                shape.extendsShape().orElse(null),
                shape.properties().stream()
                        .map(this::toPropertyDefinition)
                        .toList());
    }

    private PropertyDefinition toPropertyDefinition(HsdPropertyDef prop) {
        return new PropertyDefinition(
                resolveName(prop),
                prop.pathIri().orElse(null),
                prop.datatype().orElse(null),
                prop.nodeShapeRef().orElse(null),
                prop.enumerationRef().orElse(null),
                Boolean.parseBoolean(prop.uri().orElse("false")),
                prop.minCount().orElse(0),
                prop.maxCount().orElse(1));
    }

    private EnumerationDefinition toEnumerationDefinition(HsdEnumeration enumDef) {
        return new EnumerationDefinition(
                enumDef.getId(),
                resolveName(enumDef),
                enumDef.members().stream()
                        .map(m -> new EnumerationDefinition.Member(m.getId(), resolveName(m)))
                        .toList());
    }

    private String resolveName(HsdNamed named) {
        return named.hsdName()
                .or(named::label)
                .orElseGet(() -> fallbackName(named.getId()));
    }

    private String fallbackName(String iri) {
        var hash = iri.lastIndexOf('#');
        if (hash >= 0 && hash < iri.length() - 1) return iri.substring(hash + 1);
        var slash = iri.lastIndexOf('/');
        if (slash >= 0 && slash < iri.length() - 1) return iri.substring(slash + 1);
        return iri;
    }
}
