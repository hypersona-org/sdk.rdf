package com.example.domain;

import java.lang.Boolean;
import java.lang.String;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.JsonLdContext;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.hypersona.sdk.rdf.validation.ValidationResult;

@Rdf
@Type("https://example.org/ontology#Event")
@JsonLdContext({"https://example.org/contexts/event1.jsonld", "https://example.org/contexts/event2.jsonld"})
public interface BaseEvent {
    @Id
    URI getId();

    @Predicate("https://example.org/ontology#title")
    String title();

    @Predicate("https://example.org/ontology#startedAt")
    Optional<OffsetDateTime> startedAt();

    @Predicate("https://example.org/ontology#active")
    Boolean active();

    @Predicate("https://example.org/ontology#priority")
    Optional<Priority> priority();

    @Predicate("https://example.org/ontology#title")
    void setTitle(String title);

    @Predicate("https://example.org/ontology#startedAt")
    void setStartedAt(OffsetDateTime startedAt);

    @Predicate("https://example.org/ontology#active")
    void setActive(Boolean active);

    @Predicate("https://example.org/ontology#priority")
    void setPriority(Priority priority);

    default void validate() {
    }

    default ValidationResult validationResult() {
        return ValidationResult.valid();
    }
}
