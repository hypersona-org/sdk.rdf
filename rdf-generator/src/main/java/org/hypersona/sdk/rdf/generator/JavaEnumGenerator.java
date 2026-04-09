package org.hypersona.sdk.rdf.generator;

import com.squareup.javapoet.*;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdMember;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/**
 * Generates {@code @RdfEnum}-annotated Java enum classes from a {@link ParsedOntology}.
 * <p>
 * Each {@link HsdEnumeration} produces one enum file. Members become enum constants.
 * {@code @RdfValue} is added to constants whose IRI does not follow the
 * {@code baseIri + constantName} convention.
 */
public class JavaEnumGenerator {

    private static final Logger LOG = Logger.getLogger(JavaEnumGenerator.class.getName());

    private static final String ANNOTATION_PACKAGE = "org.hypersona.sdk.rdf.proxy.annotations";
    private static final ClassName RDF_ENUM_ANNOTATION = ClassName.get(ANNOTATION_PACKAGE, "RdfEnum");
    private static final ClassName RDF_VALUE_ANNOTATION = ClassName.get(ANNOTATION_PACKAGE, "RdfValue");

    private final String packageName;

    public JavaEnumGenerator(String packageName) {
        this.packageName = packageName;
    }

    public List<Path> generate(ParsedOntology ontology, Path outputDir) throws IOException {
        var generatedFiles = new ArrayList<Path>();
        for (var enumeration : ontology.enumerations()) {
            var javaFile = generateEnum(enumeration);
            javaFile.writeTo(outputDir);
            generatedFiles.add(outputDir.resolve(
                    packageName.replace('.', '/') + "/" + enumeration.name() + ".java"));
        }
        return generatedFiles;
    }

    JavaFile generateEnum(HsdEnumeration enumeration) {
        var members = enumeration.members();
        var baseIri = computeBaseIri(members);

        var enumBuilder = TypeSpec.enumBuilder(enumeration.name())
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(AnnotationSpec.builder(RDF_ENUM_ANNOTATION)
                        .addMember("value", "$S", baseIri)
                        .build());

        for (var member : members) {
            var constantName = toJavaConstantName(member.name());
            var memberIri = member.getId();

            if ((baseIri + constantName).equals(memberIri)) {
                // IRI matches convention — no @RdfValue needed
                enumBuilder.addEnumConstant(constantName);
            } else {
                // IRI doesn't match convention — add @RdfValue override
                var annotationSpec = AnnotationSpec.builder(RDF_VALUE_ANNOTATION)
                        .addMember("value", "$S", memberIri)
                        .build();
                enumBuilder.addEnumConstant(constantName, TypeSpec.anonymousClassBuilder("")
                        .addAnnotation(annotationSpec)
                        .build());
            }
        }

        return JavaFile.builder(packageName, enumBuilder.build())
                .indent("    ")
                .build();
    }

    /**
     * Computes the common namespace prefix (up to the last {@code #} or {@code /})
     * shared by all member IRIs. Returns an empty string if members are empty or
     * have no common prefix.
     */
    static String computeBaseIri(List<HsdMember> members) {
        if (members.isEmpty()) return "";
        return members.stream()
                .map(m -> extractNamespace(m.getId()))
                .reduce((a, b) -> a.equals(b) ? a : "")
                .orElse("");
    }

    private static String extractNamespace(String iri) {
        if (iri == null) return "";
        var hash = iri.lastIndexOf('#');
        if (hash >= 0) return iri.substring(0, hash + 1);
        var slash = iri.lastIndexOf('/');
        if (slash >= 0) return iri.substring(0, slash + 1);
        return "";
    }

    /**
     * Converts a member name (from {@code rdfs:label}, {@code hsd:name}, or IRI fragment)
     * into a valid Java enum constant identifier in {@code UPPER_SNAKE_CASE}.
     */
    static String toJavaConstantName(String name) {
        if (name == null || name.isEmpty()) return "_UNKNOWN";
        var result = name
                .replaceAll("([a-z])([A-Z])", "$1_$2")  // camelCase → snake_case
                .replaceAll("[^a-zA-Z0-9]", "_")          // non-alphanumeric → _
                .replaceAll("_+", "_")                     // collapse consecutive _
                .replaceAll("^_+|_+$", "")                 // trim leading/trailing _
                .toUpperCase(Locale.ROOT);
        if (!result.isEmpty() && Character.isDigit(result.charAt(0))) {
            result = "_" + result;
        }
        return result.isEmpty() ? "_UNKNOWN" : result;
    }
}
