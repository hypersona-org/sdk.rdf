package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.HsdPackage;

import java.util.Optional;
import java.util.function.Function;

/**
 * Context passed to {@link OntologyValidator} implementations during validation.
 * Carries the per-package source-file resolver that {@link org.hypersona.sdk.rdf.generator.ontology.ParsedOntology}
 * itself does not model.
 */
record ValidationContext(Function<HsdPackage, Optional<String>> sourceFileFor) {}
