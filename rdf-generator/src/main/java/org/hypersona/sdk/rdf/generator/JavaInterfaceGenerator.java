package org.hypersona.sdk.rdf.generator;

import com.squareup.javapoet.*;
import org.hypersona.sdk.rdf.generator.model.DomainModel;
import org.hypersona.sdk.rdf.generator.model.PropertyDefinition;
import org.hypersona.sdk.rdf.generator.model.ShapeDefinition;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;

import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * Generates {@code @Rdf}-annotated Java interfaces from a {@link DomainModel}.
 * <p>
 * Each {@link ShapeDefinition} produces one interface file. Properties become
 * methods annotated with {@code @Predicate}. Cardinality determines whether the
 * return type is {@code T}, {@code Optional<T>}, or {@code List<T>}.
 */
public class JavaInterfaceGenerator {

    // Annotation class names — referenced by string to avoid compile-time dependency on :rdf
    private static final ClassName RDF_ANNOTATION = ClassName.get("org.hypersona.sdk.rdf.reader.annotations", "Rdf");
    private static final ClassName TYPE_ANNOTATION = ClassName.get("org.hypersona.sdk.rdf.reader.annotations", "Type");
    private static final ClassName PREDICATE_ANNOTATION = ClassName.get("org.hypersona.sdk.rdf.reader.annotations", "Predicate");
    private static final ClassName ID_ANNOTATION = ClassName.get("org.hypersona.sdk.rdf.reader.annotations", "Id");
    private static final ClassName JSON_LD_CONTEXT_ANNOTATION = ClassName.get("org.hypersona.sdk.rdf.reader.annotations", "JsonLdContext");

    private static final Map<String, TypeName> XSD_TYPE_MAP = Map.of(
            HsdVocabulary.XSD_STRING, TypeName.get(String.class),
            HsdVocabulary.XSD_INTEGER, TypeName.get(Integer.class),
            HsdVocabulary.XSD_INT, TypeName.get(int.class),
            HsdVocabulary.XSD_DATE_TIME, TypeName.get(OffsetDateTime.class),
            HsdVocabulary.XSD_BOOLEAN, TypeName.get(String.class) // boolean not yet in RdfReader GETTERS
    );

    private final String packageName;

    public JavaInterfaceGenerator(String packageName) {
        this.packageName = packageName;
    }

    /**
     * Generates Java interface source files for all shapes in the domain model.
     *
     * @param model     the parsed domain model
     * @param outputDir the root output directory for generated sources
     * @return list of generated file paths
     */
    public List<Path> generate(DomainModel model, Path outputDir) throws IOException {
        var shapeIndex = model.shapesByIri();
        var generatedFiles = new ArrayList<Path>();

        for (var shape : model.shapes()) {
            var javaFile = generateInterface(shape, shapeIndex);
            javaFile.writeTo(outputDir);
            generatedFiles.add(outputDir.resolve(
                    packageName.replace('.', '/') + "/" + shape.name() + ".java"));
        }

        return generatedFiles;
    }

    JavaFile generateInterface(ShapeDefinition shape, Map<String, ShapeDefinition> shapeIndex) {
        var interfaceBuilder = TypeSpec.interfaceBuilder(shape.name())
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(RDF_ANNOTATION);

        // @Type annotation
        if (shape.targetClassIri() != null) {
            interfaceBuilder.addAnnotation(AnnotationSpec.builder(TYPE_ANNOTATION)
                    .addMember("value", "$S", shape.targetClassIri())
                    .build());
        }

        // @JsonLdContext annotation
        if (!shape.jsonLdContexts().isEmpty()) {
            var contextAnnotation = AnnotationSpec.builder(JSON_LD_CONTEXT_ANNOTATION);
            if (shape.jsonLdContexts().size() == 1) {
                contextAnnotation.addMember("value", "$S", shape.jsonLdContexts().get(0));
            } else {
                var format = new StringBuilder("{");
                for (int i = 0; i < shape.jsonLdContexts().size(); i++) {
                    if (i > 0) format.append(", ");
                    format.append("$S");
                }
                format.append("}");
                contextAnnotation.addMember("value", format.toString(),
                        shape.jsonLdContexts().toArray());
            }
            interfaceBuilder.addAnnotation(contextAnnotation.build());
        }

        // extends clause
        if (shape.extendsShapeRef() != null) {
            var parentShape = shapeIndex.get(shape.extendsShapeRef());
            if (parentShape != null) {
                interfaceBuilder.addSuperinterface(
                        ClassName.get(packageName, parentShape.name()));
            }
        }

        // @Id String getId()
        interfaceBuilder.addMethod(MethodSpec.methodBuilder("getId")
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(ID_ANNOTATION)
                .returns(String.class)
                .build());

        // Property methods (skip properties without a predicate IRI)
        for (var prop : shape.properties()) {
            if (prop.pathIri() != null) {
                interfaceBuilder.addMethod(generatePropertyMethod(prop, shapeIndex));
            }
        }

        // void validate()
        interfaceBuilder.addMethod(MethodSpec.methodBuilder("validate")
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .returns(void.class)
                .build());

        return JavaFile.builder(packageName, interfaceBuilder.build())
                .indent("    ")
                .build();
    }

    private MethodSpec generatePropertyMethod(PropertyDefinition prop, Map<String, ShapeDefinition> shapeIndex) {
        var method = MethodSpec.methodBuilder(prop.name())
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(AnnotationSpec.builder(PREDICATE_ANNOTATION)
                        .addMember("value", "$S", prop.pathIri())
                        .build());

        var baseType = resolveBaseType(prop, shapeIndex);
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

    private TypeName resolveBaseType(PropertyDefinition prop, Map<String, ShapeDefinition> shapeIndex) {
        // URI reference → String (deferred: IRI)
        if (prop.isUri()) {
            return TypeName.get(String.class);
        }

        // Enumeration → String (deferred: proper enum type)
        if (prop.isEnumeration()) {
            return TypeName.get(String.class);
        }

        // Nested shape → reference to generated interface
        if (prop.isNestedShape()) {
            var refShape = shapeIndex.get(prop.nodeShapeRef());
            if (refShape != null) {
                return ClassName.get(packageName, refShape.name());
            }
            // Fallback if shape not found in model
            return TypeName.get(String.class);
        }

        // Literal datatype
        if (prop.isLiteral()) {
            return XSD_TYPE_MAP.getOrDefault(prop.datatype(), TypeName.get(String.class));
        }

        // Default fallback
        return TypeName.get(String.class);
    }
}
