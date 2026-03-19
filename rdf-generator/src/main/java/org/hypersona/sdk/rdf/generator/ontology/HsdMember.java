package org.hypersona.sdk.rdf.generator.ontology;

import org.hypersona.sdk.rdf.reader.annotations.Rdf;

/**
 * Proxy interface for reading enumeration member resources from an ontology model.
 * Members typically only have {@code rdfs:label} or {@code hsd:name} for their display name.
 */
@Rdf
public interface HsdMember extends HsdNamed {
}
