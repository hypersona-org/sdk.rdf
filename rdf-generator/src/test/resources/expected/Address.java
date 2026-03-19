package com.example.domain;

import java.lang.String;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Type;

@Rdf
@Type("https://example.org/ontology#Address")
public interface Address {
    @Id
    String getId();

    @Predicate("https://example.org/ontology#street")
    String street();

    @Predicate("https://example.org/ontology#city")
    String city();

    default void validate() {
    }
}
