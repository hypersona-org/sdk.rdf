package com.example.domain;

import java.lang.Integer;
import java.lang.String;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.JsonLdContext;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.hypersona.sdk.rdf.validation.ValidationResult;

@Rdf
@Type("https://example.org/ontology#Person")
@JsonLdContext("https://example.org/contexts/person.jsonld")
public interface Person {
    @Id
    String getId();

    @Predicate("https://example.org/ontology#name")
    String name();

    @Predicate("https://example.org/ontology#age")
    Optional<Integer> age();

    @Predicate("https://example.org/ontology#email")
    List<String> emails();

    @Predicate("https://example.org/ontology#address")
    Optional<Address> address();

    @Predicate("https://example.org/ontology#status")
    Status status();

    @Predicate("https://example.org/ontology#employer")
    Optional<URI> employer();

    @Predicate(
            value = "https://example.org/ontology#score",
            datatype = "http://www.w3.org/2001/XMLSchema#nonNegativeInteger"
    )
    Optional<Integer> score();

    @Predicate("https://example.org/ontology#name")
    void setName(String name);

    @Predicate("https://example.org/ontology#age")
    void setAge(Integer age);

    @Predicate("https://example.org/ontology#email")
    void setEmails(List<String> emails);

    @Predicate("https://example.org/ontology#address")
    void setAddress(Address address);

    @Predicate("https://example.org/ontology#status")
    void setStatus(Status status);

    @Predicate("https://example.org/ontology#employer")
    void setEmployer(URI employer);

    @Predicate(
            value = "https://example.org/ontology#score",
            datatype = "http://www.w3.org/2001/XMLSchema#nonNegativeInteger"
    )
    void setScore(Integer score);

    default void validate() {
    }

    default ValidationResult validationResult() {
        return ValidationResult.valid();
    }
}
