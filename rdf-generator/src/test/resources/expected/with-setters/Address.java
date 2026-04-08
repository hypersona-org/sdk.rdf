package com.example.domain;

import java.lang.String;
import org.hypersona.sdk.rdf.proxy.annotations.Id;
import org.hypersona.sdk.rdf.proxy.annotations.Predicate;
import org.hypersona.sdk.rdf.proxy.annotations.Rdf;
import org.hypersona.sdk.rdf.proxy.annotations.Type;

@Rdf
@Type("https://example.org/ontology#Address")
public interface Address {
    @Id
    String getId();

    @Predicate("https://example.org/ontology#street")
    String street();

    @Predicate("https://example.org/ontology#city")
    String city();

    @Predicate("https://example.org/ontology#street")
    void setStreet(String street);

    @Predicate("https://example.org/ontology#city")
    void setCity(String city);

    default void validate() {
    }
}
