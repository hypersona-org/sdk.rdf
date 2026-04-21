package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.exceptions.InvalidRdfProxyException;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.validation.ErrorKind;
import org.hypersona.sdk.rdf.validation.ValidationResult;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class ValidationResultTest {

    private final JsonLdToRdfConverter converter = JsonLdHelper.getJsonLdToRdfConverter();

    // -------------------------------------------------------------------------
    // Interfaces used by the tests
    // -------------------------------------------------------------------------

    @Rdf
    public interface SimplePerson {
        @Id
        String getId();

        @Predicate("uri:name")
        String name();

        @Predicate("uri:age")
        Integer age();

        ValidationResult validationResult();

        void validate();
    }

    @Rdf
    public interface Address {
        @Id
        String getId();

        @Predicate("uri:street")
        String street();

        ValidationResult validationResult();

        void validate();
    }

    @Rdf
    public interface PersonWithAddress {
        @Id
        String getId();

        @Predicate("uri:name")
        String name();

        @Predicate("uri:address")
        Address address();

        ValidationResult validationResult();

        void validate();
    }

    @Rdf
    public interface PersonWithAddressList {
        @Id
        String getId();

        @Predicate("uri:name")
        String name();

        @Predicate("uri:address")
        List<Address> addresses();

        ValidationResult validationResult();

        void validate();
    }

    @Rdf
    public interface BadInt {
        @Id
        String getId();

        @Predicate("uri:count")
        Integer count();

        ValidationResult validationResult();

        void validate();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private <T> T proxy(String jsonLd, String id, Class<T> proxyClass) {
        var model = converter.toRdf4jModel(jsonLd);
        var rdfProxy = new RdfProxy(model, SimpleValueFactory.getInstance().createIRI(id));
        return (T) Proxy.newProxyInstance(
                ValidationResultTest.class.getClassLoader(),
                new Class[]{proxyClass},
                new RdfProxyInvocationHandler(rdfProxy, x -> x, proxyClass));
    }

    // -------------------------------------------------------------------------
    // Test cases
    // -------------------------------------------------------------------------

    @Test
    void validWhenAllBindingsPopulated() {
        var person = proxy("""
                {
                    "@id": "uri:person-1",
                    "uri:name": "Alice",
                    "uri:age": 30
                }
                """, "uri:person-1", SimplePerson.class);

        var result = person.validationResult();

        assertThat(result.isValid()).isTrue();
        assertThat(result.errors()).isEmpty();
    }

    @Test
    void invalidWithMissingError_whenSingleNullField() {
        var person = proxy("""
                {
                    "@id": "uri:person-1",
                    "uri:name": "Alice"
                }
                """, "uri:person-1", SimplePerson.class);

        var result = person.validationResult();

        assertThat(result.isInvalid()).isTrue();
        assertThat(result.errors()).hasSize(1);
        assertThat(result.errors().getFirst().kind()).isEqualTo(ErrorKind.MISSING);
        assertThat(result.errors().getFirst().path()).isEqualTo("age");
    }

    @Test
    void aggregatesMultipleErrors() {
        var person = proxy("""
                {
                    "@id": "uri:person-1"
                }
                """, "uri:person-1", SimplePerson.class);

        var result = person.validationResult();

        assertThat(result.isInvalid()).isTrue();
        assertThat(result.errors()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(result.errors()).allMatch(e -> e.kind() == ErrorKind.MISSING);
    }

    @Nested
    class NestedProxy {

        @Test
        void errorPathUsesDottedForm() {
            var person = proxy("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Alice",
                        "uri:address": {
                            "@id": "uri:addr-1"
                        }
                    }
                    """, "uri:person-1", PersonWithAddress.class);

            var result = person.validationResult();

            assertThat(result.isInvalid()).isTrue();
            assertThat(result.errors()).hasSize(1);
            assertThat(result.errors().getFirst().path()).isEqualTo("address.street");
            assertThat(result.errors().getFirst().kind()).isEqualTo(ErrorKind.MISSING);
        }

        @Test
        void validWhenNestedProxyPopulated() {
            var person = proxy("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Alice",
                        "uri:address": {
                            "@id": "uri:addr-1",
                            "uri:street": "Main St"
                        }
                    }
                    """, "uri:person-1", PersonWithAddress.class);

            var result = person.validationResult();

            assertThat(result.isValid()).isTrue();
        }
    }

    @Nested
    class ProxyList {

        @Test
        void errorPathUsesIndexedForm() {
            var person = proxy("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Alice",
                        "uri:address": [
                            { "@id": "uri:addr-1", "uri:street": "Main St" },
                            { "@id": "uri:addr-2" }
                        ]
                    }
                    """, "uri:person-1", PersonWithAddressList.class);

            var result = person.validationResult();

            assertThat(result.isInvalid()).isTrue();
            var paths = result.errors().stream().map(e -> e.path()).toList();
            assertThat(paths).contains("addresses[1].street");
        }

        @Test
        void validWhenAllListItemsPopulated() {
            var person = proxy("""
                    {
                        "@id": "uri:person-1",
                        "uri:name": "Alice",
                        "uri:address": [
                            { "@id": "uri:addr-1", "uri:street": "Main St" },
                            { "@id": "uri:addr-2", "uri:street": "Oak Ave" }
                        ]
                    }
                    """, "uri:person-1", PersonWithAddressList.class);

            var result = person.validationResult();

            assertThat(result.isValid()).isTrue();
        }
    }

    @Test
    void unparseableKindAndCausePopulated_whenGetterThrows() {
        // "not-a-number" cannot be parsed as Integer
        var bad = proxy("""
                {
                    "@id": "uri:bad-1",
                    "uri:count": "not-a-number"
                }
                """, "uri:bad-1", BadInt.class);

        var result = bad.validationResult();

        assertThat(result.isInvalid()).isTrue();
        assertThat(result.errors()).hasSize(1);
        assertThat(result.errors().getFirst().kind()).isEqualTo(ErrorKind.UNPARSEABLE);
        assertThat(result.errors().getFirst().cause()).isNotNull();
    }

    @Test
    void validateThrows_andResultMatchesValidationResult() {
        var person = proxy("""
                {
                    "@id": "uri:person-1",
                    "uri:name": "Alice"
                }
                """, "uri:person-1", SimplePerson.class);

        var result = person.validationResult();

        var exception = catchThrowableOfType(person::validate, InvalidRdfProxyException.class);
        assertThat(exception).isNotNull();
        assertThat(exception.getResult()).isEqualTo(result);
    }

    @Test
    void backCompatibility_interfaceWithOnlyValidate_stillWorks() {
        @Rdf
        interface LegacyProxy {
            @Id
            String getId();

            @Predicate("uri:name")
            String name();

            void validate();
        }

        var p = proxy("""
                {
                    "@id": "uri:p1"
                }
                """, "uri:p1", LegacyProxy.class);

        assertThatThrownBy(p::validate)
                .isInstanceOf(InvalidRdfProxyException.class)
                .satisfies(ex -> assertThat(((InvalidRdfProxyException) ex).getResult().isInvalid()).isTrue());
    }
}
