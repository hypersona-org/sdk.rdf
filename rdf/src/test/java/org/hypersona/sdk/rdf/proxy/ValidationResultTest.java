package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.JsonLdHelper;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.exceptions.InvalidRdfProxyException;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.validation.ErrorKind;
import org.hypersona.sdk.rdf.validation.ValidationError;
import org.hypersona.sdk.rdf.validation.ValidationResult;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.catchThrowableOfType;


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

    private final SimpleValueFactory vf = SimpleValueFactory.getInstance();

    @SuppressWarnings("unchecked")
    private <T> T proxy(String jsonLd, String id, Class<T> proxyClass) {
        var model = converter.toRdf4jModel(jsonLd);
        var rdfProxy = new RdfProxy(model, vf.createIRI(id));
        return (T) Proxy.newProxyInstance(
                ValidationResultTest.class.getClassLoader(),
                new Class[]{proxyClass},
                new RdfProxyInvocationHandler(rdfProxy, x -> x, proxyClass));
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Model model, String id, Class<T> proxyClass) {
        var rdfProxy = new RdfProxy(model, vf.createIRI(id));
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
            // Build the model directly so the address sub-model exists (non-empty) but has no street
            var model = new ModelBuilder()
                    .subject("uri:person-1")
                    .add("uri:name", "Alice")
                    .add(vf.createIRI("uri:address"), vf.createIRI("uri:addr-1"))
                    .subject("uri:addr-1")
                    .add("uri:type", "Address")   // ensures sub-model is non-empty
                    .build();

            var person = proxy(model, "uri:person-1", PersonWithAddress.class);

            var result = person.validationResult();

            assertThat(result.isInvalid()).isTrue();
            assertThat(result.errors()).hasSize(1);
            assertThat(result.errors().getFirst().path()).isEqualTo("address.street");
            assertThat(result.errors().getFirst().kind()).isEqualTo(ErrorKind.MISSING);
        }

        @Test
        void validWhenNestedProxyPopulated() {
            var model = new ModelBuilder()
                    .subject("uri:person-1")
                    .add("uri:name", "Alice")
                    .add(vf.createIRI("uri:address"), vf.createIRI("uri:addr-1"))
                    .subject("uri:addr-1")
                    .add("uri:street", "Main St")
                    .build();

            var person = proxy(model, "uri:person-1", PersonWithAddress.class);

            var result = person.validationResult();

            assertThat(result.isValid()).isTrue();
        }
    }

    @Nested
    class ProxyList {

        @Test
        void errorPathUsesIndexedForm() {
            var model = new ModelBuilder()
                    .subject("uri:person-1")
                    .add("uri:name", "Alice")
                    .add(vf.createIRI("uri:address"), vf.createIRI("uri:addr-1"))
                    .add(vf.createIRI("uri:address"), vf.createIRI("uri:addr-2"))
                    .subject("uri:addr-1")
                    .add("uri:street", "Main St")
                    .subject("uri:addr-2")
                    .add("uri:type", "Address")   // non-empty sub-model but no street
                    .build();

            var person = proxy(model, "uri:person-1", PersonWithAddressList.class);

            var result = person.validationResult();

            assertThat(result.isInvalid()).isTrue();
            var paths = result.errors().stream().map(ValidationError::path).toList();
            // The list order depends on model ordering; at least one address is missing street
            assertThat(paths).anyMatch(p -> p.matches("addresses\\[\\d+\\]\\.street"));
        }

        @Test
        void validWhenAllListItemsPopulated() {
            var model = new ModelBuilder()
                    .subject("uri:person-1")
                    .add("uri:name", "Alice")
                    .add(vf.createIRI("uri:address"), vf.createIRI("uri:addr-1"))
                    .add(vf.createIRI("uri:address"), vf.createIRI("uri:addr-2"))
                    .subject("uri:addr-1")
                    .add("uri:street", "Main St")
                    .subject("uri:addr-2")
                    .add("uri:street", "Oak Ave")
                    .build();

            var person = proxy(model, "uri:person-1", PersonWithAddressList.class);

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

        var nonThrowingResult = person.validationResult();

        var exception = catchThrowableOfType(InvalidRdfProxyException.class, person::validate);
        assertThat(exception).isNotNull();
        var throwingResult = exception.getResult();
        // Both should agree on validity and the same set of error paths/kinds
        assertThat(throwingResult.isInvalid()).isTrue();
        assertThat(throwingResult.errors().stream().map(ValidationError::path).toList())
                .isEqualTo(nonThrowingResult.errors().stream().map(ValidationError::path).toList());
        assertThat(throwingResult.errors().stream().map(ValidationError::kind).toList())
                .isEqualTo(nonThrowingResult.errors().stream().map(ValidationError::kind).toList());
    }

    @Nested
    class DirectApi {

        @Test
        void invalidRejectsEmptyErrorList() {
            assertThatThrownBy(() -> ValidationResult.invalid(List.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void proxyErrorsCarryNoShapeLocation() {
            var error = new ValidationError("a", "missing a", ErrorKind.MISSING, null);

            assertThat(error.property()).isNull();
            assertThat(error.focus()).isNull();
            assertThat(error.value()).isNull();
        }

        @Test
        void withPathPrefixKeepsShapeLocation() {
            var vf = org.eclipse.rdf4j.model.impl.SimpleValueFactory.getInstance();
            var property = vf.createIRI("urn:shape:Todo_name");
            var focus = vf.createIRI("urn:todo:1");
            var value = vf.createLiteral("two");
            var result = ValidationResult.invalid(List.of(new ValidationError(
                    "name", "expected at most 1 value, found 2", ErrorKind.CARDINALITY, null, property, focus, value)));

            var error = result.withPathPrefix("checklist.").errors().getFirst();

            assertThat(error.path()).isEqualTo("checklist.name");
            assertThat(error.kind()).isEqualTo(ErrorKind.CARDINALITY);
            assertThat(error.property()).isEqualTo(property);
            assertThat(error.focus()).isEqualTo(focus);
            assertThat(error.value()).isEqualTo(value);
        }

        @Test
        void mergeCombinesErrorsFromBothResults() {
            var first = ValidationResult.invalid(List.of(
                    new ValidationError("a", "missing a", ErrorKind.MISSING, null)));
            var second = ValidationResult.invalid(List.of(
                    new ValidationError("b", "missing b", ErrorKind.MISSING, null)));

            var merged = first.merge(second);

            assertThat(merged.isInvalid()).isTrue();
            assertThat(merged.errors().stream().map(ValidationError::path).toList())
                    .containsExactly("a", "b");
        }

        @Test
        void mergeWithValidReturnsOriginalErrors() {
            var invalid = ValidationResult.invalid(List.of(
                    new ValidationError("a", "missing a", ErrorKind.MISSING, null)));

            var merged = invalid.merge(ValidationResult.valid());

            assertThat(merged.errors().stream().map(ValidationError::path).toList())
                    .containsExactly("a");
        }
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
