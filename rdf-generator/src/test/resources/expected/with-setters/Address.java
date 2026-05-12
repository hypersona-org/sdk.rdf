package com.example.domain;

import java.lang.String;
import java.net.URI;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.hypersona.sdk.rdf.validation.ValidationResult;

@Rdf
@Type("https://example.org/ontology#Address")
public interface Address {
    @Id
    URI getId();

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

    default ValidationResult validationResult() {
        return ValidationResult.valid();
    }
}
