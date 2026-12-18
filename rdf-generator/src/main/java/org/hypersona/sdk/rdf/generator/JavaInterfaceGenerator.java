package org.hypersona.sdk.rdf.generator;

import com.palantir.javapoet.*;
import org.hypersona.sdk.rdf.generator.ontology.HsdEnumeration;
import org.hypersona.sdk.rdf.generator.ontology.HsdPropertyDef;
import org.hypersona.sdk.rdf.generator.ontology.HsdShape;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;
import org.hypersona.sdk.rdf.validation.ValidationResult;

import org.eclipse.rdf4j.model.Value;

import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.logging.Level;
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
    private static final String VALUE = "value";
    private static final ClassName RDF_ANNOTATION = ClassName.get(PACKAGE_NAME, "Rdf");
    private static final ClassName TYPE_ANNOTATION = ClassName.get(PACKAGE_NAME, "Type");
    private static final ClassName PREDICATE_ANNOTATION = ClassName.get(PACKAGE_NAME, "Predicate");
    private static final ClassName ID_ANNOTATION = ClassName.get(PACKAGE_NAME, "Id");
    private static final ClassName JSON_LD_CONTEXT_ANNOTATION = ClassName.get(PACKAGE_NAME, "JsonLdContext");

    private static final Map<String, TypeName> XSD_TYPE_MAP = Map.of(
            HsdVocabulary.XSD_STRING, TypeName.get(String.class),
            HsdVocabulary.XSD_INTEGER, TypeName.get(Integer.class),
            HsdVocabulary.XSD_INT, TypeName.get(int.class),
            HsdVocabulary.XSD_NON_NEGATIVE_INTEGER, TypeName.get(Integer.class),
            HsdVocabulary.XSD_DATE_TIME, TypeName.get(OffsetDateTime.class),
            HsdVocabulary.XSD_BOOLEAN, TypeName.get(Boolean.class)
    );

    /**
     * XSD types whose Java representation is shared with another XSD type, requiring an explicit
     * {@code datatype} on {@code @Predicate} to preserve round-trip fidelity when serializing.
     */
    private static final Set<String> XSD_NEEDS_EXPLICIT_DATATYPE = Set.of(
            HsdVocabulary.XSD_NON_NEGATIVE_INTEGER,
            // The JSON text is a Java String; the setter writes it as an rdf:JSON literal, not xsd:string.
            HsdVocabulary.RDF_JSON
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
            var path = outputDir.resolve(Path.of(packageName.replace('.', '/'), shape.name() + ".java"));
            generatedFiles.add(path);
        }

        for (var union : unionPlan.unions()) {
            var unionPath = writeSyntheticUnion(union, outputDir);
            generatedFiles.add(unionPath);
        }

        return generatedFiles;
    }

    /** {@code @JsonLdContext("a")} for one context, {@code @JsonLdContext({"a", "b"})} for several. */
    private static AnnotationSpec jsonLdContextAnnotation(List<String> contexts) {
        var format = contexts.size() == 1 ? "$S" : "{" + String.join(", ", Collections.nCopies(contexts.size(), "$S")) + "}";
        return AnnotationSpec.builder(JSON_LD_CONTEXT_ANNOTATION)
                .addMember(VALUE, format, contexts.toArray())
                .build();
    }

    private void addParent(TypeSpec.Builder interfaceBuilder, HsdShape shape, String parentIri,
                           Map<String, HsdShape> shapeIndex) {
        var parentShape = shapeIndex.get(parentIri);
        if (parentShape != null) {
            interfaceBuilder.addSuperinterface(ClassName.get(packageName, parentShape.name()));
        } else {
            LOG.log(Level.WARNING,
                    "Shape ''{0}'' extends unknown shape IRI ''{1}'' — extends clause skipped",
                    new Object[]{shape.name(), parentIri});
        }
    }

    JavaFile generateInterface(HsdShape shape, Map<String, HsdShape> shapeIndex,
                                Map<String, HsdEnumeration> enumerationIndex,
                                UnionPlan unionPlan) {
        var interfaceBuilder = TypeSpec.interfaceBuilder(shape.name())
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(RDF_ANNOTATION);

        if (unionPlan.isMember(shape.getId().toString())) {
            interfaceBuilder.addModifiers(Modifier.NON_SEALED);
        }

        // @Type annotation
        shape.targetClass().ifPresent(tc ->
                interfaceBuilder.addAnnotation(AnnotationSpec.builder(TYPE_ANNOTATION)
                        .addMember(VALUE, "$S", tc)
                        .build()));

        var contexts = JsonLdContexts.flatten(shape, shapeIndex);
        if (!contexts.isEmpty()) {
            interfaceBuilder.addAnnotation(jsonLdContextAnnotation(contexts));
        }

        // extends clause
        shape.extendsShape().ifPresent(parentIri -> addParent(interfaceBuilder, shape, parentIri, shapeIndex));

        // Synthetic union superinterfaces (when this shape is a permitted member)
        for (var unionName : unionPlan.unionsFor(shape.getId().toString())) {
            interfaceBuilder.addSuperinterface(ClassName.get(packageName, unionName));
        }

        // @Id IRI getId() — union members inherit this from the sealed interface
        if (!unionPlan.isMember(shape.getId().toString())) {
            interfaceBuilder.addMethod(MethodSpec.methodBuilder("getId")
                    .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                    .addAnnotation(ID_ANNOTATION)
                    .returns(URI.class)
                    .build());
        }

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
        var predicateAnnotation = AnnotationSpec.builder(PREDICATE_ANNOTATION)
                .addMember(VALUE, "$S", pathIri);
        prop.datatype()
                .filter(dt -> !prop.isAnyValue())
                .filter(XSD_NEEDS_EXPLICIT_DATATYPE::contains)
                .ifPresent(dt -> predicateAnnotation.addMember("datatype", "$S", dt));

        var method = MethodSpec.methodBuilder(prop.name())
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(predicateAnnotation.build());
        var linksTo = ShapeSchemaWriter.linksTo(prop);
        if (linksTo != null) {
            // An IRI may hold "*/", which would end the Javadoc comment early.
            method.addJavadoc("$L\n", linksTo.replace("*/", "*&#47;"));
        }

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
        var setterAnnotation = AnnotationSpec.builder(PREDICATE_ANNOTATION)
                .addMember(VALUE, "$S", pathIri);
        prop.datatype()
                .filter(dt -> !prop.isAnyValue())
                .filter(XSD_NEEDS_EXPLICIT_DATATYPE::contains)
                .ifPresent(dt -> setterAnnotation.addMember("datatype", "$S", dt));
        return MethodSpec.methodBuilder(setterName)
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(setterAnnotation.build())
                .returns(void.class)
                .addParameter(paramType, name)
                .build();
    }

    private TypeName resolveBaseType(HsdShape shape, HsdPropertyDef prop,
                                      Map<String, HsdShape> shapeIndex,
                                      Map<String, HsdEnumeration> enumerationIndex,
                                      UnionPlan unionPlan) {
        if (prop.isAnyValue()) {
            return ClassName.get(Value.class);
        }

        if (prop.isUnion()) {
            var unionName = unionPlan.unionNameFor(shape, prop);
            if (unionName != null) {
                return ClassName.get(packageName, unionName);
            }
            LOG.log(Level.WARNING,
                    "Union property ''{0}'' on shape ''{1}'' resolved no members — falling back to String",
                    new Object[]{prop.name(), shape.name()});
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
            LOG.log(Level.WARNING,
                    "Enumeration ref ''{0}'' not found in ontology — falling back to URI",
                    new Object[]{enumRef});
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

    private Path writeSyntheticUnion(UnionPlan.Union union, Path outputDir) throws IOException {
        var interfaceBuilder = TypeSpec.interfaceBuilder(union.name())
                .addModifiers(Modifier.PUBLIC, Modifier.SEALED)
                .addAnnotation(RDF_ANNOTATION);

        for (var member : union.memberSimpleNames()) {
            interfaceBuilder.addPermittedSubclass(ClassName.get(packageName, member));
        }

        interfaceBuilder.addMethod(MethodSpec.methodBuilder("getId")
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(ID_ANNOTATION)
                .returns(URI.class)
                .build());

        var javaFile = JavaFile.builder(packageName, interfaceBuilder.build())
                .indent("    ")
                .build();
        javaFile.writeTo(outputDir);

        return outputDir.resolve(Path.of(packageName.replace('.', '/'), union.name() + ".java"));
    }
}
