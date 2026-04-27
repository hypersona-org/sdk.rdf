package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.exceptions.InvalidRdfProxyException;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.hypersona.sdk.rdf.ModelAssert.assertThatModel;
import static org.junit.jupiter.api.Assertions.*;

class MutableRdfProxyProxyTest {
    private final JsonLdToRdfConverter converter = JsonLdHelper.getJsonLdToRdfConverter();

    @Rdf
    public interface Person extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:name") String getName();
        @Predicate("uri:name") void setName(String name);
        @Predicate("uri:age") Integer getAge();
        @Predicate("uri:age") void setAge(Integer age);
        @Predicate("uri:email") Optional<String> getEmail();
        @Predicate("uri:email") void setEmail(String email);
        @Predicate("uri:date") OffsetDateTime getDate();
        @Predicate("uri:date") void setDate(OffsetDateTime date);
        @Predicate("uri:active") Boolean getActive();
        @Predicate("uri:active") void setActive(Boolean active);
    }

    @Rdf
    public interface PersonWithAddress extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:name") String getName();
        @Predicate("uri:name") void setName(String name);
        @Predicate("uri:address") Address getAddress();
        @Predicate("uri:address") void setAddress(Address address);
    }

    @Rdf
    public interface Address {
        @Id String getId();
        @Predicate("uri:street") String getStreet();
        @Predicate("uri:street") void setStreet(String street);
    }

    @Rdf
    public interface PersonWithTags extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:tag") List<String> getTags();
        @Predicate("uri:tag") void setTags(List<String> tags);
    }

    @Rdf
    public interface PersonWithValidation {
        @Id String getId();
        @Predicate("uri:name") String getName();
        @Predicate("uri:name") void setName(String name);
        void validate();
    }

    @Rdf
    public interface PersonWithAddresses extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:address") List<Address> getAddresses();
        @Predicate("uri:address") void setAddresses(List<Address> addresses);
    }

    @Rdf
    @Type("uri:typed-person")
    public interface TypedPerson extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:name") String getName();
        @Predicate("uri:name") void setName(String name);
    }

    @Rdf
    public interface PersonWithIntTags extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:score") List<String> getScores();
        @Predicate("uri:score") void setScores(List<String> scores);
    }

    @Rdf
    public interface PersonWithCount extends RdfProxyAware {
        @Id String getId();
        @Predicate(value = "uri:count", datatype = "http://www.w3.org/2001/XMLSchema#nonNegativeInteger")
        Integer getCount();
        @Predicate(value = "uri:count", datatype = "http://www.w3.org/2001/XMLSchema#nonNegativeInteger")
        void setCount(Integer count);
    }

    @Nested
    class ScalarSetters {

        @Test
        void setAndReadBackString() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setName("Alice");

            assertThat(person.getName(), is(equalTo("Alice")));
        }

        @Test
        void setAndReadBackInteger() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:age": 25 }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setAge(30);

            assertThat(person.getAge(), is(equalTo(30)));
        }

        @Test
        void setAndReadBackBoolean() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:active": true }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setActive(false);

            assertThat(person.getActive(), is(equalTo(false)));
        }

        @Test
        void setAndReadBackDateTime() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:date": "2023-01-01T00:00:00Z" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            var newDate = OffsetDateTime.parse("2025-06-15T12:00:00Z");
            person.setDate(newDate);

            assertThat(person.getDate(), is(equalTo(newDate)));
        }

        @Test
        void setValueWhereNoneExisted() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setName("Alice");

            assertThat(person.getName(), is(equalTo("Alice")));
        }
    }

    @Nested
    class DatatypeOverride {

        @Test
        void setterStampsExplicitDatatypeOnLiteral() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithCount.class);
            person.setCount(5);

            var vf = SimpleValueFactory.getInstance();
            assertThatModel(person.getProxy().getModel()).containsTriple(
                    vf.createIRI("uri:person-1"),
                    vf.createIRI("uri:count"),
                    vf.createLiteral("5", vf.createIRI("http://www.w3.org/2001/XMLSchema#nonNegativeInteger"))
            );
        }

        @Test
        void setterWithDatatypeOverrideRoundTrips() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithCount.class);
            person.setCount(42);

            assertThat(person.getCount(), is(equalTo(42)));
        }
    }

    @Nested
    class NullRemoval {

        @Test
        void setNullRemovesStatement() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setName(null);

            assertThat(person.getName(), is(nullValue()));
        }

        @Test
        void setNullOnOptionalReturnsEmpty() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:email": "bob@example.com" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setEmail(null);

            assertThat(person.getEmail(), is(Optional.empty()));
        }
    }

    @Nested
    class OriginalModelUnchanged {

        @Test
        void originalModelIsNotModified() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");
            int originalSize = rdfProxy.getModel().size();

            var person = rdfProxy.asMutable(Person.class);
            person.setName("Alice");
            person.setEmail("alice@example.com");

            // Original model should be untouched
            assertThat(rdfProxy.getModel().size(), is(equalTo(originalSize)));
            var originalPerson = rdfProxy.as(Person.class);
            assertThat(originalPerson.getName(), is(equalTo("Bob")));
        }
    }

    @Nested
    class ModelReflectsMutations {

        @Test
        void getProxyReturnsModelWithMutations() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setName("Alice");

            Model updatedModel = person.getProxy().getModel();

            assertThatModel(updatedModel)
                    .containsTriple("uri:person-1", "uri:name", "Alice");
        }
    }

    @Nested
    class ReadOnlyProxyRejectsSetter {

        @Test
        void setterOnReadOnlyProxyThrows() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");

            var person = rdfProxy.as(Person.class);

            assertThrows(UnsupportedOperationException.class, () -> person.setName("Alice"));
        }
    }

    @Nested
    class ListSetters {

        @Test
        void setListOfStrings() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:tag": ["a", "b"] }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithTags.class);
            person.setTags(List.of("x", "y", "z"));

            assertThat(person.getTags(), containsInAnyOrder("x", "y", "z"));
        }

        @Test
        void setEmptyListRemovesAll() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:tag": ["a", "b"] }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithTags.class);
            person.setTags(List.of());

            assertThat(person.getTags(), is(empty()));
        }

        @Test
        void setNullListRemovesAll() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:tag": ["a", "b"] }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithTags.class);
            person.setTags(null);

            assertThat(person.getTags(), is(empty()));
        }
    }

    @Nested
    class EqualsHashCodeValidate {

        @Test
        void equalsWorksWithSetterMethodsDefined() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var personA = rdfProxy.asMutable(PersonWithValidation.class);
            var personB = rdfProxy.asMutable(PersonWithValidation.class);

            assertEquals(personA, personB);
            assertEquals(personA.hashCode(), personB.hashCode());
        }

        @Test
        void equalsReflectsMutations() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var personA = rdfProxy.asMutable(PersonWithValidation.class);
            var personB = rdfProxy.asMutable(PersonWithValidation.class);
            personB.setName("Bob");

            assertNotEquals(personA, personB);
        }

        @Test
        void validateWorksOnMutableProxy() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithValidation.class);

            assertDoesNotThrow(person::validate);
        }
    }

    @Nested
    class NestedProxySetters {

        @Test
        void setNestedProxy() {
            var addressProxy = proxyFor("""
                    { "@id": "uri:addr-1", "uri:street": "123 Main St" }
                    """, "uri:addr-1");
            var address = addressProxy.asMutable(Address.class);

            var personProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Bob" }
                    """, "uri:person-1");
            var person = personProxy.asMutable(PersonWithAddress.class);
            person.setAddress(address);

            var retrievedAddress = person.getAddress();
            assertThat(retrievedAddress, is(not(nullValue())));
            assertThat(retrievedAddress.getStreet(), is(equalTo("123 Main St")));
        }

        @Test
        void setNestedProxyToNullRemovesLink() {
            var personProxy = proxyFor("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Bob",
                        "uri:address": {
                            "@id": "uri:addr-1",
                            "uri:street": "123 Main St"
                        }
                    }
                    """, "uri:person-1");
            var person = personProxy.asMutable(PersonWithAddress.class);
            person.setAddress(null);

            assertThat(person.getAddress(), is(nullValue()));
        }
    }

    @Rdf
    public interface PersonWithLong extends RdfProxyAware {
        @Id String getId();
        @Predicate("uri:bignum") Long getBignum();
        @Predicate("uri:bignum") void setBignum(Long bignum);
    }

    @Nested
    class FallbackTypeConversion {

        @Test
        void setUnknownTypeUsesToStringFallback() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithLong.class);
            person.setBignum(999L);

            // Verify via model since Long isn't a registered getter type
            assertThatModel(person.getProxy().getModel())
                    .containsTriple("uri:person-1", "uri:bignum", "999");
        }
    }

    @Nested
    class ScalarSettersOverwrite {

        @Test
        void overwriteExistingValueMultipleTimes() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setName("Bob");
            person.setName("Charlie");

            assertThat(person.getName(), is(equalTo("Charlie")));
        }

        @Test
        void setMultipleFieldsIndependently() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice", "uri:age": 25 }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);
            person.setName("Bob");
            person.setAge(42);

            assertAll(
                    () -> assertThat(person.getName(), is(equalTo("Bob"))),
                    () -> assertThat(person.getAge(), is(equalTo(42))));
        }
    }

    @Nested
    class ListOfProxiesSetters {

        @Test
        void setListOfProxies() {
            var addr1Proxy = proxyFor("""
                    { "@id": "uri:addr-1", "uri:street": "First St" }
                    """, "uri:addr-1");
            var addr1 = addr1Proxy.asMutable(Address.class);

            var addr2Proxy = proxyFor("""
                    { "@id": "uri:addr-2", "uri:street": "Second St" }
                    """, "uri:addr-2");
            var addr2 = addr2Proxy.asMutable(Address.class);

            var personProxy = proxyFor("""
                    { "@id": "uri:person-1" }
                    """, "uri:person-1");
            var person = personProxy.asMutable(PersonWithAddresses.class);
            person.setAddresses(List.of(addr1, addr2));

            var addresses = person.getAddresses();
            assertThat(addresses, hasSize(2));
            var streets = addresses.stream().map(Address::getStreet).toList();
            assertThat(streets, containsInAnyOrder("First St", "Second St"));
        }

        @Test
        void setEmptyListOfProxiesRemovesAll() {
            var personProxy = proxyFor("""
                    {
                        "@id": "uri:person-1",
                        "uri:address": [{
                            "@id": "uri:addr-1",
                            "uri:street": "First St"
                        }]
                    }
                    """, "uri:person-1");
            var person = personProxy.asMutable(PersonWithAddresses.class);
            person.setAddresses(List.of());

            assertThat(person.getAddresses(), is(empty()));
        }

        @Test
        void replaceExistingListOfProxies() {
            var personProxy = proxyFor("""
                    {
                        "@id": "uri:person-1",
                        "uri:address": [{
                            "@id": "uri:addr-1",
                            "uri:street": "Old St"
                        }]
                    }
                    """, "uri:person-1");
            var person = personProxy.asMutable(PersonWithAddresses.class);

            var newAddrProxy = proxyFor("""
                    { "@id": "uri:addr-new", "uri:street": "New St" }
                    """, "uri:addr-new");
            var newAddr = newAddrProxy.asMutable(Address.class);
            person.setAddresses(List.of(newAddr));

            var addresses = person.getAddresses();
            assertThat(addresses, hasSize(1));
            assertThat(addresses.get(0).getStreet(), is(equalTo("New St")));
        }
    }

    @Nested
    class AsMutableWithDynamicResolver {

        @Test
        void asMutableWithResolver() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:resolved:name": "Alice" }
                    """, "uri:person-1");

            DynamicResolver resolver = iri -> iri.replace("uri:name", "uri:resolved:name");
            var person = rdfProxy.asMutable(Person.class, resolver);

            assertThat(person.getName(), is(equalTo("Alice")));
        }

        @Test
        void asMutableWithResolverSetterWorks() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:resolved:name": "Alice" }
                    """, "uri:person-1");

            DynamicResolver resolver = iri -> iri.replace("uri:name", "uri:resolved:name");
            var person = rdfProxy.asMutable(Person.class, resolver);
            person.setName("Bob");

            assertThat(person.getName(), is(equalTo("Bob")));
        }
    }

    @Nested
    class AsMutableWithTypeValidation {

        @Test
        void asMutableRespectsTypeAnnotation() {
            var rdfProxy = proxyFor("""
                    {
                        "@id": "uri:person-1",
                        "http://www.w3.org/1999/02/22-rdf-syntax-ns#type": "uri:typed-person",
                        "uri:name": "Alice"
                    }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(TypedPerson.class);
            person.setName("Bob");

            assertThat(person.getName(), is(equalTo("Bob")));
        }

        @Test
        void asMutableThrowsOnTypeMismatch() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            assertThrows(IllegalArgumentException.class,
                    () -> rdfProxy.asMutable(TypedPerson.class));
        }
    }

    @Nested
    class ToStringOnMutableProxy {

        @Test
        void toStringWorksOnMutableProxy() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);

            assertDoesNotThrow(person::toString);
        }
    }

    @Nested
    class ValidateAfterMutation {

        @Test
        void validateFailsAfterSettingRequiredValueToNull() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithValidation.class);
            person.setName(null);

            assertThrows(InvalidRdfProxyException.class, person::validate);
        }

        @Test
        void validatePassesAfterSettingValue() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithValidation.class);
            person.setName("Alice");

            assertDoesNotThrow(person::validate);
        }
    }

    @Nested
    class HashCodeAfterMutation {

        @Test
        void hashCodeChangesAfterMutation() {
            var rdfProxy = proxyFor("""
                    { "@id": "uri:person-1", "uri:name": "Alice" }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(PersonWithValidation.class);
            int hashBefore = person.hashCode();
            person.setName("Bob");
            int hashAfter = person.hashCode();

            assertNotEquals(hashBefore, hashAfter);
        }
    }

    @Nested
    class NestedProxyReplace {

        @Test
        void replaceExistingNestedProxy() {
            var personProxy = proxyFor("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Bob",
                        "uri:address": {
                            "@id": "uri:addr-1",
                            "uri:street": "Old St"
                        }
                    }
                    """, "uri:person-1");
            var person = personProxy.asMutable(PersonWithAddress.class);

            var newAddrProxy = proxyFor("""
                    { "@id": "uri:addr-2", "uri:street": "New St" }
                    """, "uri:addr-2");
            var newAddress = newAddrProxy.asMutable(Address.class);
            person.setAddress(newAddress);

            assertThat(person.getAddress().getStreet(), is(equalTo("New St")));
            assertThat(person.getAddress().getId(), is(equalTo("uri:addr-2")));
        }
    }

    @Nested
    class ReadOnlyGettersStillWork {

        @Test
        void gettersWorkOnMutableProxyWithoutMutation() {
            var rdfProxy = proxyFor("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Alice",
                        "uri:age": 30,
                        "uri:email": "alice@example.com",
                        "uri:date": "2023-06-15T12:00:00Z"
                    }
                    """, "uri:person-1");

            var person = rdfProxy.asMutable(Person.class);

            assertAll(
                    () -> assertThat(person.getId(), is(equalTo("uri:person-1"))),
                    () -> assertThat(person.getName(), is(equalTo("Alice"))),
                    () -> assertThat(person.getAge(), is(equalTo(30))),
                    () -> assertThat(person.getEmail(), is(Optional.of("alice@example.com"))),
                    () -> assertThat(person.getDate(), is(equalTo(OffsetDateTime.parse("2023-06-15T12:00:00Z")))));
        }
    }

    @Nested
    class SetNullOnNestedProxyAddress {

        @Test
        void setNullOnProxyClearsPredicateStatements() {
            var personProxy = proxyFor("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Bob",
                        "uri:address": {
                            "@id": "uri:addr-1",
                            "uri:street": "123 Main St"
                        }
                    }
                    """, "uri:person-1");
            var person = personProxy.asMutable(PersonWithAddress.class);
            person.setAddress(null);

            Model model = person.getProxy().getModel();

            assertThatModel(model.filter(
                    SimpleValueFactory.getInstance().createIRI("uri:person-1"),
                    SimpleValueFactory.getInstance().createIRI("uri:address"),
                    null))
                    .isEmpty();
        }
    }

    private RdfProxy proxyFor(String jsonLd, String id) {
        var model = converter.toRdf4jModel(jsonLd);
        return new RdfProxy(model, SimpleValueFactory.getInstance().createIRI(id));
    }
}
