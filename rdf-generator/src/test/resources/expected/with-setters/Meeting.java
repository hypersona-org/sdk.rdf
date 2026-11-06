package com.example.domain;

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
@Type("https://example.org/ontology#Meeting")
@JsonLdContext({"https://example.org/contexts/event1.jsonld", "https://example.org/contexts/event2.jsonld"})
public interface Meeting extends BaseEvent {
    @Id
    URI getId();

    @Predicate("https://example.org/ontology#organizer")
    String organizer();

    @Predicate("https://example.org/ontology#attendee")
    List<String> attendees();

    @Predicate("https://example.org/ontology#venue")
    Optional<String> venue();

    @Predicate("https://example.org/ontology#organizer")
    void setOrganizer(String organizer);

    @Predicate("https://example.org/ontology#attendee")
    void setAttendees(List<String> attendees);

    @Predicate("https://example.org/ontology#venue")
    void setVenue(String venue);

    default void validate() {
    }

    default ValidationResult validationResult() {
        return ValidationResult.valid();
    }
}
