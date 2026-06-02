package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.ontology.*;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.proxy.RdfProxy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Parses RDF ontology files into {@link ParsedOntology} using {@link RdfProxy} proxy binding.
 */
public class OntologyParser {

    private static final ValueFactory VF = SimpleValueFactory.getInstance();

    public ParsedOntology parse(Path file) throws IOException {
        var format = Rio.getParserFormatForFileName(file.getFileName().toString())
                .orElseThrow(() -> new IllegalArgumentException("Unsupported RDF format: " + file));

        try (InputStream in = Files.newInputStream(file)) {
            var model = Rio.parse(in, file.toUri().toString(), format);
            return extractOntology(model, Optional.of(file.toString()));
        }
    }

    public ParsedOntology parse(InputStream in, RDFFormat format, String baseUri) throws IOException {
        var model = Rio.parse(in, baseUri, format);
        return extractOntology(model, Optional.empty());
    }

    public ParsedOntology parseAll(List<Path> files) throws IOException {
        var allShapes = new ArrayList<HsdShape>();
        var allEnumerations = new ArrayList<HsdEnumeration>();
        var allPackages = new ArrayList<HsdPackage>();
        // maps each package IRI to the file it came from
        Map<String, String> packageSourceFiles = new LinkedHashMap<>();

        for (var file : files) {
            var format = Rio.getParserFormatForFileName(file.getFileName().toString())
                    .orElseThrow(() -> new IllegalArgumentException("Unsupported RDF format: " + file));
            Model model;
            try (InputStream in = Files.newInputStream(file)) {
                model = Rio.parse(in, file.toUri().toString(), format);
            }
            var shapes = extractShapes(model);
            var enumerations = extractEnumerations(model);
            var packages = extractPackages(model);
            allShapes.addAll(shapes);
            allEnumerations.addAll(enumerations);
            allPackages.addAll(packages);
            var filePath = file.toString();
            packages.forEach(p -> packageSourceFiles.put(p.getId().toString(), filePath));
        }

        // Compute diagnostics against the MERGED global index
        Set<String> globalKnownIris = new HashSet<>();
        allShapes.stream().filter(s -> s.getId() != null).map(s -> s.getId().toString()).forEach(globalKnownIris::add);
        allEnumerations.stream().filter(e -> e.getId() != null).map(e -> e.getId().toString()).forEach(globalKnownIris::add);

        var diagnostics = new ArrayList<OntologyDiagnostic>();
        for (var pkg : allPackages) {
            String subjectIri = pkg.getId().toString();
            String sourceFile = packageSourceFiles.get(pkg.getId().toString());
            for (var containsIri : pkg.contains()) {
                if (!globalKnownIris.contains(containsIri)) {
                    diagnostics.add(new OntologyDiagnostic(
                            OntologyDiagnostic.Severity.WARNING,
                            "DANGLING_CONTAINS",
                            "hsd:contains target '" + containsIri + "' is not a known hsd:Shape or hsd:Enumeration",
                            subjectIri,
                            containsIri,
                            Optional.of(sourceFile)));
                }
            }
        }

        return new ParsedOntology(allShapes, allEnumerations, allPackages, diagnostics);
    }

    ParsedOntology extractOntology(Model model, Optional<String> sourceFile) {
        var shapes = extractShapes(model);
        var enumerations = extractEnumerations(model);
        var packages = extractPackages(model);
        var diagnostics = computeDiagnostics(packages, shapes, enumerations, sourceFile);
        return new ParsedOntology(shapes, enumerations, packages, diagnostics);
    }

    private List<OntologyDiagnostic> computeDiagnostics(
            List<HsdPackage> packages,
            List<HsdShape> shapes,
            List<HsdEnumeration> enumerations,
            Optional<String> sourceFile) {

        Set<String> knownIris = new HashSet<>();
        shapes.stream().filter(s -> s.getId() != null).map(s -> s.getId().toString()).forEach(knownIris::add);
        enumerations.stream().filter(e -> e.getId() != null).map(e -> e.getId().toString()).forEach(knownIris::add);

        var diagnostics = new ArrayList<OntologyDiagnostic>();
        for (var pkg : packages) {
            String subjectIri = pkg.getId().toString();
            for (var containsIri : pkg.contains()) {
                if (!knownIris.contains(containsIri)) {
                    diagnostics.add(new OntologyDiagnostic(
                            OntologyDiagnostic.Severity.WARNING,
                            "DANGLING_CONTAINS",
                            "hsd:contains target '" + containsIri + "' is not a known hsd:Shape or hsd:Enumeration",
                            subjectIri,
                            containsIri,
                            sourceFile));
                }
            }
        }
        return diagnostics;
    }

    private List<HsdShape> extractShapes(Model model) {
        return findSubjects(model, HsdVocabulary.SHAPE).stream()
                .map(subject -> new RdfProxy(model, subject).as(HsdShape.class))
                .toList();
    }

    private List<HsdEnumeration> extractEnumerations(Model model) {
        return findSubjects(model, HsdVocabulary.ENUMERATION).stream()
                .map(subject -> new RdfProxy(model, subject).as(HsdEnumeration.class))
                .toList();
    }

    private List<HsdPackage> extractPackages(Model model) {
        return findSubjects(model, HsdVocabulary.PACKAGE).stream()
                .map(subject -> new RdfProxy(model, subject).as(HsdPackage.class))
                .toList();
    }

    private Set<Resource> findSubjects(Model model, String typeIri) {
        return model.filter(null, VF.createIRI(HsdVocabulary.RDF_TYPE), VF.createIRI(typeIri))
                .subjects();
    }
}
