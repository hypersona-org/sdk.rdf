package com.example.domain;

import java.lang.Integer;
import java.lang.String;
import java.util.List;
import java.util.Optional;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Type;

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
    String status();

    @Predicate("https://example.org/ontology#employer")
    Optional<String> employer();

    default void validate() {
    }
}
