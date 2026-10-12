package org.hypersona.sdk.rdf.generator;

import org.hypersona.sdk.rdf.generator.ontology.OntologyDiagnostic;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;

import java.util.List;

/**
 * SPI for ontology validators executed sequentially after parsing.
 * Each validator receives the fully assembled {@link ParsedOntology} and a
 * {@link ValidationContext} providing runtime context (e.g., source-file resolution)
 * that the ontology record itself does not carry.
 */
interface OntologyValidator {

    List<OntologyDiagnostic> validate(ParsedOntology ontology, ValidationContext ctx);
}
