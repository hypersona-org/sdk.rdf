# Proxy Validation

`@Rdf` proxy interfaces can expose two equivalent validation entry points:

- `void validate()` — throws [`InvalidRdfProxyException`](../rdf/src/main/java/org/hypersona/sdk/rdf/exceptions/InvalidRdfProxyException.java) if the bound RDF is invalid.
- `ValidationResult validationResult()` — never throws; returns a structured result that callers can inspect, render in a UI, or branch on.

Both methods are recognised by signature in [`RdfProxyInvocationHandler`](../rdf/src/main/java/org/hypersona/sdk/rdf/proxy/RdfProxyInvocationHandler.java) — any default body on the interface is ignored. Declare either, both, or neither; they share a single underlying collector.

## What is validated

Validation inspects every data-binding method on the proxy (`@Predicate`/`@Id`/`@Type` getters) and reports three kinds of problems, one per binding:

| `ErrorKind` | Triggered when |
|-------------|----------------|
| `MISSING` | The getter returned `null` (a required value has no matching triple). |
| `UNPARSEABLE` | The getter threw while extracting or parsing the RDF value (e.g. malformed integer literal). The wrapping `InvocationTargetException`'s cause is captured on the error. |
| `INVALID_SUBPROXY` | A nested `@Rdf` proxy failed its own validation (reported via its aggregated errors, prefixed with the parent binding's path). |

Validation recurses into:

- Single `@Rdf`-typed bindings — errors prefixed with `<bindingName>.`.
- `List<@Rdf>` bindings — errors prefixed with `<bindingName>[i].` for each index.

Literal, `IRI`/`URI`, and enum bindings are validated for presence only; no further structural checks are applied.

Validation is **not** declarative — it does not enforce cardinality, regex, or datatype rules beyond what the getter itself attempts. For stricter rules, add them in code that inspects the `ValidationResult`.

## `ValidationResult`

Source: [`rdf/src/main/java/org/hypersona/sdk/rdf/validation/`](../rdf/src/main/java/org/hypersona/sdk/rdf/validation/).

```java
public final class ValidationResult implements Serializable {
    public static ValidationResult valid();
    public static ValidationResult invalid(List<ValidationError> errors);

    public List<ValidationError> errors();
    public boolean isValid();
    public boolean isInvalid();

    /** Human-readable aggregated message; used as the exception message. */
    public String summary();

    /** Returns a copy with every error's path prefixed by `<prefix>`. */
    public ValidationResult withPathPrefix(String prefix);

    /** Concatenates the errors of this result and `other`. */
    public ValidationResult merge(ValidationResult other);
}
```

`ValidationResult` is immutable. `valid()` is a shared singleton; `invalid(...)` rejects an empty list.

```java
public record ValidationError(
    String path,         // e.g. "name", "addresses[0].street"
    String message,
    ErrorKind kind,
    Throwable cause,     // nullable — set for UNPARSEABLE from proxy validation
    IRI property,        // nullable — the hsd:Property that failed (runtime shape validation)
    Resource focus,      // nullable — the node that was checked (runtime shape validation)
    Value value          // nullable — the offending value (runtime shape validation)
) implements Serializable {
    public ValidationError(String path, String message, ErrorKind kind, Throwable cause); // proxy validation
}

public enum ErrorKind {
    MISSING, UNPARSEABLE, INVALID_SUBPROXY,              // proxy and shape validation
    CARDINALITY, DATATYPE, NOT_IN_ENUMERATION, NOT_AN_IRI, MIN_LENGTH // shape validation only
}
```

Proxy validation leaves `property`, `focus` and `value` null. `ShapeValidator` in `rdf-generator` fills them; see [Runtime shape validation](rdf-generator.md#runtime-shape-validation).

## Usage

### Non-throwing variant

```java
@Rdf
public interface Person {
    @Id URI getId();

    @Predicate("https://schema.org/name")
    String getName();

    @Predicate("https://schema.org/age")
    int getAge();

    ValidationResult validationResult();
}

var person = rdfProxy.as(Person.class);
var result = person.validationResult();

if (result.isInvalid()) {
    for (var error : result.errors()) {
        log.warn("{} at {}: {}", error.kind(), error.path(), error.message());
    }
}
```

### Throwing variant

```java
@Rdf
public interface Person {
    // ...
    void validate();
}

try {
    person.validate();
} catch (InvalidRdfProxyException ex) {
    ValidationResult result = ex.getResult();
    // structured access to every error, same shape as validationResult()
}
```

`validate()` aggregates **all** errors into a single exception — it does not short-circuit on the first bad binding. `ex.getMessage()` equals `result.summary()`: a semicolon-joined rendering like `[MISSING] name: Value is missing; [UNPARSEABLE] age: Value could not be parsed`.

### Coexistence

Both methods may be declared on the same interface. They share the same collector; calling `validate()` throws iff `validationResult().isInvalid()` is true, and the exception's `getResult()` returns the same structure.

## Nested proxies and lists

Error paths identify the failing binding:

```
name                      // top-level MISSING
address.street            // nested proxy MISSING
addresses[2].postalCode   // list element MISSING
```

Recursion resolves sub-proxies by looking up their invocation handler and calling the same collector — no reflective `validate()` round-trip is involved. Sub-interfaces do not need to declare `validate()` or `validationResult()` for their fields to be inspected.

## Generator support

The code generator (`rdf-generator`) emits **both** methods on every generated `@Rdf` interface:

```java
default void validate() {
}

default ValidationResult validationResult() {
    return ValidationResult.valid();
}
```

The default bodies are never executed — the handler intercepts both by signature. They exist only to make the methods callable on the interface.

## Serialization

`ValidationResult`, `ValidationError`, and `ErrorKind` all implement `Serializable`. `ValidationError.cause` is the only field that may break serialization if a caught `Throwable` is itself non-serializable; handle accordingly if you transport results across process boundaries.
