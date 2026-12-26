package org.hypersona.sdk.rdf.generator;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.generator.ontology.*;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.proxy.RdfProxy;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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

    private final List<OntologyValidator> validators;

    /** Public constructor — wires the default validator chain. */
    public OntologyParser() {
        this(List.of(new DanglingContainsValidator(), new DanglingDependsOnValidator(), new DuplicateMembershipValidator(),
                new LinkClassValidator(), new MinLengthValidator()));
    }

    /** Package-private constructor for tests and Phase-2 extension. */
    OntologyParser(List<OntologyValidator> validators) {
        this.validators = List.copyOf(validators);
    }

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
            var fileOntology = extractFromModel(model);
            allShapes.addAll(fileOntology.shapes());
            allEnumerations.addAll(fileOntology.enumerations());
            allPackages.addAll(fileOntology.packages());
            var filePath = file.toString();
            fileOntology.packages().forEach(p -> {
                if (p.getId() != null) packageSourceFiles.put(p.getId().toString(), filePath);
            });
        }

        // Build merged ontology (no diagnostics yet) and run validator chain
        var merged = new ParsedOntology(
                List.copyOf(allShapes),
                List.copyOf(allEnumerations),
                List.copyOf(allPackages),
                List.of());

        var ctx = new ValidationContext(
                pkg -> pkg.getId() == null
                        ? Optional.empty()
                        : Optional.ofNullable(packageSourceFiles.get(pkg.getId().toString())));

        var diagnostics = runValidators(merged, ctx);
        return new ParsedOntology(merged.shapes(), merged.enumerations(), merged.packages(), diagnostics);
    }

    ParsedOntology extractOntology(Model model, Optional<String> sourceFile) {
        var ontology = extractFromModel(model);
        var ctx = new ValidationContext(pkg -> sourceFile);
        var diagnostics = runValidators(ontology, ctx);
        return new ParsedOntology(ontology.shapes(), ontology.enumerations(), ontology.packages(), diagnostics);
    }

    /**
     * Extracts shapes, enumerations, and packages from a single RDF model.
     * Returns a {@link ParsedOntology} with an empty diagnostics list — callers
     * are responsible for running the validator chain afterwards.
     */
    private ParsedOntology extractFromModel(Model model) {
        var shapes = extractShapes(model);
        var enumerations = extractEnumerations(model);
        var packages = extractPackages(model);
        return new ParsedOntology(shapes, enumerations, packages, List.of());
    }

    private List<OntologyDiagnostic> runValidators(ParsedOntology ontology, ValidationContext ctx) {
        var diagnostics = new ArrayList<OntologyDiagnostic>();
        for (var validator : validators) {
            diagnostics.addAll(validator.validate(ontology, ctx));
        }
        return List.copyOf(diagnostics);
    }

    private List<HsdShape> extractShapes(Model model) {
        return findSubjects(model, HsdVocabulary.SHAPE).stream()
                .<HsdShape>map(subject -> new ParsedShape(new RdfProxy(model, subject).as(HsdShape.class),
                        properties(model, subject)))
                .toList();
    }

    /**
     * Binds each property over the whole model. {@link HsdShape#properties()} copies a sub-model per
     * property that follows every reachable shape, so on connected packages each read grows with the package.
     */
    private List<HsdPropertyDef> properties(Model model, Resource shape) {
        return model.filter(shape, VF.createIRI(HsdVocabulary.PROPERTY), null).objects().stream()
                .filter(Value::isResource)
                .map(property -> new RdfProxy(model, (Resource) property).as(HsdPropertyDef.class))
                .toList();
    }

    private record ParsedShape(HsdShape shape, List<HsdPropertyDef> properties) implements HsdShape {

        @Override
        public URI getId() {
            return shape.getId();
        }

        @Override
        public Optional<String> hsdName() {
            return shape.hsdName();
        }

        @Override
        public Optional<String> label() {
            return shape.label();
        }

        @Override
        public Optional<String> targetClass() {
            return shape.targetClass();
        }

        @Override
        public List<String> jsonLdContexts() {
            return shape.jsonLdContexts();
        }

        @Override
        public Optional<String> extendsShape() {
            return shape.extendsShape();
        }

        @Override
        public Optional<String> icon() {
            return shape.icon();
        }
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
