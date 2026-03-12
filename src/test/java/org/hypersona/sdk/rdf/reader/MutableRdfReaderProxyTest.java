package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.jsonld.JsonLdConverter;
import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Reader;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

class MutableRdfReaderProxyTest {
    private final JsonLdConverter converter = JsonLdHelper.getJsonLdConverter();

    @Rdf
    public interface Person extends RdfReaderAware {
        @Id String getId();
        @Predicate("uri:name") String getName();
        @Predicate("uri:name") void setName(String name);
        @Predicate("uri:age") Integer getAge();
        @Predicate("uri:age") void setAge(Integer age);
        @Predicate("uri:email") Optional<String> getEmail();
        @Predicate("uri:email") void setEmail(String email);
        @Predicate("uri:date") OffsetDateTime getDate();
        @Predicate("uri:date") void setDate(OffsetDateTime date);
        @Reader RdfReader getReader();
    }

    @Rdf
    public interface PersonWithAddress extends RdfReaderAware {
        @Id String getId();
        @Predicate("uri:name") String getName();
        @Predicate("uri:name") void setName(String name);
        @Predicate("uri:address") Address getAddress();
        @Predicate("uri:address") void setAddress(Address address);
        @Reader RdfReader getReader();
    }

    @Rdf
    public interface Address {
        @Id String getId();
        @Predicate("uri:street") String getStreet();
        @Predicate("uri:street") void setStreet(String street);
    }

    @Rdf
    public interface PersonWithTags extends RdfReaderAware {
        @Id String getId();
        @Predicate("uri:tag") List<String> getTags();
        @Predicate("uri:tag") void setTags(List<String> tags);
        @Reader RdfReader getReader();
    }

    @Rdf
    public interface PersonWithValidation {
        @Id String getId();
        @Predicate("uri:name") String getName();
        @Predicate("uri:name") void setName(String name);
        void validate();
    }

    @Nested
    class ScalarSetters {

        @Test
        void setAndReadBackString() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");

            var person = reader.asMutable(Person.class);
            person.setName("Alice");

            assertThat(person.getName(), is(equalTo("Alice")));
        }

        @Test
        void setAndReadBackInteger() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:age": 25 }
                    """, "uri:person-1");

            var person = reader.asMutable(Person.class);
            person.setAge(30);

            assertThat(person.getAge(), is(equalTo(30)));
        }

        @Test
        void setAndReadBackDateTime() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:date": "2023-01-01T00:00:00Z" }
                    """, "uri:person-1");

            var person = reader.asMutable(Person.class);
            var newDate = OffsetDateTime.parse("2025-06-15T12:00:00Z");
            person.setDate(newDate);

            assertThat(person.getDate(), is(equalTo(newDate)));
        }

        @Test
        void setValueWhereNoneExisted() {
            var reader = readerFor("""
                    { "@id": "uri:person-1" }
                    """, "uri:person-1");

            var person = reader.asMutable(Person.class);
            person.setName("Alice");

            assertThat(person.getName(), is(equalTo("Alice")));
        }
    }

    @Nested
    class NullRemoval {

        @Test
        void setNullRemovesStatement() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");

            var person = reader.asMutable(Person.class);
            person.setName(null);

            assertThat(person.getName(), is(nullValue()));
        }

        @Test
        void setNullOnOptionalReturnsEmpty() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:email": "bob@example.com" }
                    """, "uri:person-1");

            var person = reader.asMutable(Person.class);
            person.setEmail(null);

            assertThat(person.getEmail(), is(Optional.empty()));
        }
    }

    @Nested
    class OriginalModelUnchanged {

        @Test
        void originalModelIsNotModified() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");
            int originalSize = reader.getModel().size();

            var person = reader.asMutable(Person.class);
            person.setName("Alice");
            person.setEmail("alice@example.com");

            // Original model should be untouched
            assertThat(reader.getModel().size(), is(equalTo(originalSize)));
            var originalPerson = reader.as(Person.class);
            assertThat(originalPerson.getName(), is(equalTo("Bob")));
        }
    }

    @Nested
    class ModelReflectsMutations {

        @Test
        void getReaderReturnsModelWithMutations() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");

            var person = reader.asMutable(Person.class);
            person.setName("Alice");

            Model updatedModel = person.getReader().getModel();
            var vf = SimpleValueFactory.getInstance();
            var nameStatements = updatedModel.filter(
                    vf.createIRI("uri:person-1"),
                    vf.createIRI("uri:name"),
                    null);

            assertThat(nameStatements.size(), is(equalTo(1)));
            assertThat(nameStatements.iterator().next().getObject().stringValue(), is(equalTo("Alice")));
        }
    }

    @Nested
    class ReadOnlyProxyRejectsSetter {

        @Test
        void setterOnReadOnlyProxyThrows() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");

            var person = reader.as(Person.class);

            assertThrows(UnsupportedOperationException.class, () -> person.setName("Alice"));
        }
    }

    @Nested
    class ListSetters {

        @Test
        void setListOfStrings() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:tag": ["a", "b"] }
                    """, "uri:person-1");

            var person = reader.asMutable(PersonWithTags.class);
            person.setTags(List.of("x", "y", "z"));

            assertThat(person.getTags(), containsInAnyOrder("x", "y", "z"));
        }

        @Test
        void setEmptyListRemovesAll() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:tag": ["a", "b"] }
                    """, "uri:person-1");

            var person = reader.asMutable(PersonWithTags.class);
            person.setTags(List.of());

            assertThat(person.getTags(), is(empty()));
        }

        @Test
        void setNullListRemovesAll() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:tag": ["a", "b"] }
                    """, "uri:person-1");

            var person = reader.asMutable(PersonWithTags.class);
            person.setTags(null);

            assertThat(person.getTags(), is(empty()));
        }
    }

    @Nested
    class EqualsHashCodeValidate {

        @Test
        void equalsWorksWithSetterMethodsDefined() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var personA = reader.asMutable(PersonWithValidation.class);
            var personB = reader.asMutable(PersonWithValidation.class);

            assertEquals(personA, personB);
            assertEquals(personA.hashCode(), personB.hashCode());
        }

        @Test
        void equalsReflectsMutations() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var personA = reader.asMutable(PersonWithValidation.class);
            var personB = reader.asMutable(PersonWithValidation.class);
            personB.setName("Bob");

            assertNotEquals(personA, personB);
        }

        @Test
        void validateWorksOnMutableProxy() {
            var reader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var person = reader.asMutable(PersonWithValidation.class);

            assertDoesNotThrow(person::validate);
        }
    }

    @Nested
    class NestedProxySetters {

        @Test
        void setNestedProxy() {
            var addressReader = readerFor("""
                    { "@id": "uri:addr-1", "uri:street": "123 Main St" }
                    """, "uri:addr-1");
            var address = addressReader.asMutable(Address.class);

            var personReader = readerFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");
            var person = personReader.asMutable(PersonWithAddress.class);
            person.setAddress(address);

            var retrievedAddress = person.getAddress();
            assertThat(retrievedAddress, is(not(nullValue())));
            assertThat(retrievedAddress.getStreet(), is(equalTo("123 Main St")));
        }

        @Test
        void setNestedProxyToNullRemovesLink() {
            var personReader = readerFor("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Bob",
                        "uri:address": {
                            "@id": "uri:addr-1",
                            "uri:street": "123 Main St"
                        }
                    }
                    """, "uri:person-1");
            var person = personReader.asMutable(PersonWithAddress.class);
            person.setAddress(null);

            assertThat(person.getAddress(), is(nullValue()));
        }
    }

    private RdfReader readerFor(String jsonLd, String id) {
        var model = converter.toRdf4jModel(jsonLd);
        return new RdfReader(model, SimpleValueFactory.getInstance().createIRI(id));
    }
}
