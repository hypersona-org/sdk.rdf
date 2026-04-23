package org.hypersona.sdk.rdf.generator;

import com.squareup.javapoet.*;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.validation.ValidationResult;

import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.logging.Logger;

/**
 * Generates {@code @Rdf}-annotated Java interfaces from a {@link ParsedOntology}.
 * <p>
 * Each {@link HsdShape} produces one interface file. Properties become
 * methods annotated with {@code @Predicate}. Cardinality determines whether the
 * return type is {@code T}, {@code Optional<T>}, or {@code List<T>}.
 */
public class JavaInterfaceGenerator {

    private static final Logger LOG = Logger.getLogger(JavaInterfaceGenerator.class.getName());

    public static final String PACKAGE_NAME = "org.hypersona.sdk.rdf.annotation";
    private static final ClassName RDF_ANNOTATION = ClassName.get(PACKAGE_NAME, "Rdf");
    private static final ClassName TYPE_ANNOTATION = ClassName.get(PACKAGE_NAME, "Type");
    private static final ClassName PREDICATE_ANNOTATION = ClassName.get(PACKAGE_NAME, "Predicate");
    private static final ClassName ID_ANNOTATION = ClassName.get(PACKAGE_NAME, "Id");
    private static final ClassName JSON_LD_CONTEXT_ANNOTATION = ClassName.get(PACKAGE_NAME, "JsonLdContext");

    private static final Map<String, TypeName> XSD_TYPE_MAP = Map.of(
            HsdVocabulary.XSD_STRING, TypeName.get(String.class),
            HsdVocabulary.XSD_INTEGER, TypeName.get(Integer.class),
            HsdVocabulary.XSD_INT, TypeName.get(int.class),
            HsdVocabulary.XSD_DATE_TIME, TypeName.get(OffsetDateTime.class),
            HsdVocabulary.XSD_BOOLEAN, TypeName.get(Boolean.class)
    );

    private final String packageName;
    private final boolean generateSetters;

    public JavaInterfaceGenerator(String packageName, boolean generateSetters) {
        this.packageName = packageName;
        this.generateSetters = generateSetters;
    }

    /**
     * @deprecated use {@link #JavaInterfaceGenerator(String, boolean)} instead. This overload
     * preserves source and binary compatibility with 2.1.x callers. Delegates with
     * {@code generateSetters = false}.
     */
    @Deprecated(since = "2.2.0", forRemoval = false)
    public JavaInterfaceGenerator(String packageName) {
        this(packageName, false);
    }

    public List<Path> generate(ParsedOntology ontology, Path outputDir) throws IOException {
        var shapeIndex = ontology.shapesByIri();
        var enumerationIndex = ontology.enumerationsByIri();
        var unionPlan = UnionPlan.build(ontology, shapeIndex);
        var generatedFiles = new ArrayList<Path>();

        for (var shape : ontology.shapes()) {
            var javaFile = generateInterface(shape, shapeIndex, enumerationIndex, unionPlan);
            javaFile.writeTo(outputDir);
            var path = outputDir.resolve(packageName.replace('.', '/') + "/" + shape.name() + ".java");
            if (unionPlan.isMember(shape.getId())) {
                patchNonSealed(path, shape.name());
            }
            generatedFiles.add(path);
        }

        for (var union : unionPlan.unions()) {
            var unionPath = writeSyntheticUnion(union, outputDir);
            generatedFiles.add(unionPath);
        }

        return generatedFiles;
    }

    JavaFile generateInterface(HsdShape shape, Map<String, HsdShape> shapeIndex,
                                Map<String, HsdEnumeration> enumerationIndex,
                                UnionPlan unionPlan) {
        var interfaceBuilder = TypeSpec.interfaceBuilder(shape.name())
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(RDF_ANNOTATION);

        // @Type annotation
        shape.targetClass().ifPresent(tc ->
                interfaceBuilder.addAnnotation(AnnotationSpec.builder(TYPE_ANNOTATION)
                        .addMember("value", "$S", tc)
                        .build()));

        // @JsonLdContext annotation
        var contexts = shape.jsonLdContexts();
        if (!contexts.isEmpty()) {
            var contextAnnotation = AnnotationSpec.builder(JSON_LD_CONTEXT_ANNOTATION);
            if (contexts.size() == 1) {
                contextAnnotation.addMember("value", "$S", contexts.get(0));
            } else {
                var format = new StringBuilder("{");
                for (int i = 0; i < contexts.size(); i++) {
                    if (i > 0) format.append(", ");
                    format.append("$S");
                }
                format.append("}");
                contextAnnotation.addMember("value", format.toString(), contexts.toArray());
            }
            interfaceBuilder.addAnnotation(contextAnnotation.build());
        }

        // extends clause
        shape.extendsShape().ifPresent(parentIri -> {
            var parentShape = shapeIndex.get(parentIri);
            if (parentShape != null) {
                interfaceBuilder.addSuperinterface(
                        ClassName.get(packageName, parentShape.name()));
            } else {
                LOG.warning("Shape '%s' extends unknown shape IRI '%s' — extends clause skipped"
                        .formatted(shape.name(), parentIri));
            }
        });

        // Synthetic union superinterfaces (when this shape is a permitted member)
        for (var unionName : unionPlan.unionsFor(shape.getId())) {
            interfaceBuilder.addSuperinterface(ClassName.get(packageName, unionName));
        }

        // @Id String getId()
        interfaceBuilder.addMethod(MethodSpec.methodBuilder("getId")
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(ID_ANNOTATION)
                .returns(String.class)
                .build());

        // Property methods (skip properties without a predicate IRI)
        for (var prop : shape.properties()) {
            prop.pathIri().ifPresent(path ->
                    interfaceBuilder.addMethod(generatePropertyMethod(shape, prop, path, shapeIndex, enumerationIndex, unionPlan)));
        }

        // Setter methods (only when generateSetters is enabled)
        if (generateSetters) {
            for (var prop : shape.properties()) {
                prop.pathIri().ifPresent(path ->
                        interfaceBuilder.addMethod(generateSetterMethod(shape, prop, path, shapeIndex, enumerationIndex, unionPlan)));
            }
        }

        // Default bodies below are never executed — the proxy handler intercepts both methods by signature.
        interfaceBuilder.addMethod(MethodSpec.methodBuilder("validate")
                .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
                .returns(void.class)
                .build());
        interfaceBuilder.addMethod(MethodSpec.methodBuilder("validationResult")
                .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
                .returns(TypeName.get(ValidationResult.class))
                .addStatement("return $T.valid()", ValidationResult.class)
                .build());

        return JavaFile.builder(packageName, interfaceBuilder.build())
                .indent("    ")
                .build();
    }

    private MethodSpec generatePropertyMethod(HsdShape shape, HsdPropertyDef prop, String pathIri,
                                               Map<String, HsdShape> shapeIndex,
                                               Map<String, HsdEnumeration> enumerationIndex,
                                               UnionPlan unionPlan) {
        var method = MethodSpec.methodBuilder(prop.name())
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(AnnotationSpec.builder(PREDICATE_ANNOTATION)
                        .addMember("value", "$S", pathIri)
                        .build());

        var baseType = resolveBaseType(shape, prop, shapeIndex, enumerationIndex, unionPlan);
        TypeName returnType;

        if (prop.isMultiValued()) {
            returnType = ParameterizedTypeName.get(ClassName.get(List.class), baseType.box());
        } else if (!prop.isRequired()) {
            returnType = ParameterizedTypeName.get(ClassName.get(Optional.class), baseType.box());
        } else {
            returnType = baseType;
        }

        method.returns(returnType);
        return method.build();
    }

    private MethodSpec generateSetterMethod(HsdShape shape, HsdPropertyDef prop, String pathIri,
                                             Map<String, HsdShape> shapeIndex,
                                             Map<String, HsdEnumeration> enumerationIndex,
                                             UnionPlan unionPlan) {
        var baseType = resolveBaseType(shape, prop, shapeIndex, enumerationIndex, unionPlan);
        TypeName paramType;
        if (prop.isMultiValued()) {
            paramType = ParameterizedTypeName.get(ClassName.get(List.class), baseType.box());
        } else if (!prop.isRequired()) {
            paramType = baseType.box();
        } else {
            paramType = baseType;
        }
        var name = prop.name();
        var setterName = "set" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
        return MethodSpec.methodBuilder(setterName)
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(AnnotationSpec.builder(PREDICATE_ANNOTATION)
                        .addMember("value", "$S", pathIri)
                        .build())
                .returns(void.class)
                .addParameter(paramType, name)
                .build();
    }

    private TypeName resolveBaseType(HsdShape shape, HsdPropertyDef prop,
                                      Map<String, HsdShape> shapeIndex,
                                      Map<String, HsdEnumeration> enumerationIndex,
                                      UnionPlan unionPlan) {
        if (prop.isUnion()) {
            var unionName = unionPlan.unionNameFor(shape, prop);
            if (unionName != null) {
                return ClassName.get(packageName, unionName);
            }
            LOG.warning("Union property '%s' on shape '%s' resolved no members — falling back to String"
                    .formatted(prop.name(), shape.name()));
            return TypeName.get(String.class);
        }

        if (prop.isUri()) {
            return ClassName.get(URI.class);
        }

        if (prop.isEnumeration()) {
            var enumRef = prop.enumerationRef().orElse(null);
            var enumeration = enumerationIndex.get(enumRef);
            if (enumeration != null) {
                return ClassName.get(packageName, enumeration.name());
            }
            LOG.warning("Enumeration ref '%s' not found in ontology — falling back to URI"
                    .formatted(enumRef));
            return ClassName.get(URI.class);
        }

        if (prop.isNestedShape()) {
            var refShape = shapeIndex.get(prop.nodeShapeRef().orElse(null));
            if (refShape != null) {
                return ClassName.get(packageName, refShape.name());
            }
            return TypeName.get(String.class);
        }

        if (prop.isLiteral()) {
            return XSD_TYPE_MAP.getOrDefault(prop.datatype().orElse(null), TypeName.get(String.class));
        }

        return TypeName.get(String.class);
    }

    /**
     * JavaPoet 1.13 does not emit {@code non-sealed}, so we patch the source after
     * writing: replace {@code public interface <Name>} with {@code public non-sealed interface <Name>}.
     */
    private static void patchNonSealed(Path file, String typeName) throws IOException {
        var source = Files.readString(file, StandardCharsets.UTF_8);
        var needle = "public interface " + typeName;
        var replacement = "public non-sealed interface " + typeName;
        var patched = source.replace(needle, replacement);
        Files.writeString(file, patched, StandardCharsets.UTF_8);
    }

    /**
     * Emits a synthetic sealed {@code @Rdf} interface as raw source (JavaPoet 1.13 cannot
     * emit {@code sealed} / {@code permits} clauses).
     */
    private Path writeSyntheticUnion(UnionPlan.Union union, Path outputDir) throws IOException {
        var dir = outputDir.resolve(packageName.replace('.', '/'));
        Files.createDirectories(dir);
        var file = dir.resolve(union.name() + ".java");

        var permits = String.join(", ", union.memberSimpleNames());
        var source = """
                package %s;

                import org.hypersona.sdk.rdf.annotation.Rdf;

                @Rdf
                public sealed interface %s permits %s {
                }
                """.formatted(packageName, union.name(), permits);

        Files.writeString(file, source, StandardCharsets.UTF_8);
        return file;
    }
}
