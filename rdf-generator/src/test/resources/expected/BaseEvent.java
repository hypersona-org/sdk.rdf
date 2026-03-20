package com.example.domain;

import java.lang.Boolean;
import java.lang.String;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Type;

@Rdf
@Type("https://example.org/ontology#Event")
@JsonLdContext({"https://example.org/contexts/event1.jsonld", "https://example.org/contexts/event2.jsonld"})
public interface BaseEvent {
    @Id
    String getId();

    @Predicate("https://example.org/ontology#title")
    String title();

    @Predicate("https://example.org/ontology#startedAt")
    Optional<OffsetDateTime> startedAt();

    @Predicate("https://example.org/ontology#active")
    Boolean active();

    @Predicate("https://example.org/ontology#priority")
    Optional<String> priority();

    default void validate() {
    }
}
