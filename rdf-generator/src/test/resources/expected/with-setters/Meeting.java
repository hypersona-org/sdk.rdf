package com.example.domain;

import java.lang.String;
import java.util.List;
import java.util.Optional;
import org.hypersona.sdk.rdf.proxy.annotations.Id;
import org.hypersona.sdk.rdf.proxy.annotations.Predicate;
import org.hypersona.sdk.rdf.proxy.annotations.Rdf;
import org.hypersona.sdk.rdf.proxy.annotations.Type;

@Rdf
@Type("https://example.org/ontology#Meeting")
public interface Meeting extends BaseEvent {
    @Id
    String getId();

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
}
