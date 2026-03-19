package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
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
 * Parses RDF ontology files into {@link ParsedOntology} using {@link RdfReader} proxy binding.
 */
public class OntologyParser {

    private static final ValueFactory VF = SimpleValueFactory.getInstance();

    public ParsedOntology parse(Path file) throws IOException {
        var format = Rio.getParserFormatForFileName(file.getFileName().toString())
                .orElseThrow(() -> new IllegalArgumentException("Unsupported RDF format: " + file));

        try (InputStream in = Files.newInputStream(file)) {
            return parse(in, format, file.toUri().toString());
        }
    }

    public ParsedOntology parse(InputStream in, RDFFormat format, String baseUri) throws IOException {
        var model = Rio.parse(in, baseUri, format);
        return extractOntology(model);
    }

    public ParsedOntology parseAll(List<Path> files) throws IOException {
        var allShapes = new ArrayList<HsdShape>();
        var allEnums = new ArrayList<HsdEnumeration>();

        for (var file : files) {
            var ontology = parse(file);
            allShapes.addAll(ontology.shapes());
            allEnums.addAll(ontology.enumerations());
        }

        return new ParsedOntology(List.copyOf(allShapes), List.copyOf(allEnums));
    }

    ParsedOntology extractOntology(Model model) {
        return new ParsedOntology(extractShapes(model), extractEnumerations(model));
    }

    private List<HsdShape> extractShapes(Model model) {
        return findSubjects(model, HsdVocabulary.SHAPE).stream()
                .map(subject -> new RdfReader(model, subject).as(HsdShape.class))
                .toList();
    }

    private List<HsdEnumeration> extractEnumerations(Model model) {
        return findSubjects(model, HsdVocabulary.ENUMERATION).stream()
                .map(subject -> new RdfReader(model, subject).as(HsdEnumeration.class))
                .toList();
    }

    private Set<Resource> findSubjects(Model model, String typeIri) {
        return model.filter(null, VF.createIRI(HsdVocabulary.RDF_TYPE), VF.createIRI(typeIri))
                .subjects();
    }
}
