package org.hypersona.sdk.rdf.generator.ontology;

import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.hypersona.sdk.rdf.generator.vocabulary.HsdVocabulary;

import java.util.List;
import java.util.Optional;

/**
 * Proxy interface for reading {@code hsd:Package} resources from an ontology model.
 *
 * <p>A package is a distributable bundle of shapes and enumerations. It carries
 * a slug, version, owner, a list of contained resource IRIs, and optional
 * cross-package dependency references.
 */
@Rdf
@Type(HsdVocabulary.PACKAGE)
public interface HsdPackage extends HsdNamed {

    @Predicate(HsdVocabulary.SLUG)
    Optional<String> slug();

    @Predicate(HsdVocabulary.PACKAGE_VERSION)
    Optional<String> version();

    /** IRIs of the shapes/enumerations contained in this package. */
    @Predicate(HsdVocabulary.CONTAINS)
    List<String> contains();

    /** IRIs of packages this package depends on. */
    @Predicate(HsdVocabulary.DEPENDS_ON)
    List<String> dependsOn();

    /** {@code xsd:anyURI} literal — lexical form of the package owner identifier. */
    @Predicate(HsdVocabulary.PACKAGE_OWNER)
    Optional<String> owner();

    /** The name of the package's icon ({@code hsd:icon}), if it gives one. */
    @Predicate(HsdVocabulary.ICON)
    Optional<String> icon();
}
