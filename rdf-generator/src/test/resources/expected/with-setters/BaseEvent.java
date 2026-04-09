package com.example.domain;

import java.lang.Boolean;
import java.lang.String;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.hypersona.sdk.rdf.proxy.annotations.Id;
import org.hypersona.sdk.rdf.proxy.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.proxy.annotations.Predicate;
import org.hypersona.sdk.rdf.proxy.annotations.Rdf;
import org.hypersona.sdk.rdf.proxy.annotations.Type;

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
    Optional<URI> priority();

    @Predicate("https://example.org/ontology#title")
    void setTitle(String title);

    @Predicate("https://example.org/ontology#startedAt")
    void setStartedAt(OffsetDateTime startedAt);

    @Predicate("https://example.org/ontology#active")
    void setActive(Boolean active);

    @Predicate("https://example.org/ontology#priority")
    void setPriority(URI priority);

    default void validate() {
    }
}
