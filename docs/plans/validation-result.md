# Plan: `ValidationResult` data model for `@Rdf` proxy validation

## Motivation

Today, the `validate()` method on an `@Rdf` proxy (declared as `void validate()` and
recognized by `RdfProxyInvocationHandler.isValidate`) throws `InvalidRdfProxyException`
on the first problem it encounters. Callers that want to inspect *all* problems, render
them in a UI, or branch on error kind can only parse the exception message.

This plan introduces:

1. A `ValidationResult` data model describing validation outcomes.
2. A second, non-throwing validation variant that returns a `ValidationResult`.
3. A behaviour change to the throwing variant so it aggregates all errors into a
   single `InvalidRdfProxyException` (the result is attached to the exception).

## Scope

- Core `rdf/` module — new types, handler refactor, exception change.
- `rdf-generator/` module — emit the new `validationResult()` method on every
  generated interface, mirroring today's emitted `validate()`.
- No changes required to the Quarkus REST module.

## Non-goals

- Declarative validation rules (cardinality, datatype, regex, etc.). This plan
  keeps the same validation semantics as today (null / unparseable / invalid
  sub-proxy); it only changes how results are represented and surfaced.
- Changing recognition of the existing `void validate()` method name/signature.

## Public API changes

### New package `org.hypersona.sdk.rdf.validation`

Dedicated package, since these types are part of the public SDK surface.

#### `ValidationResult` (value type)

```java
public final class ValidationResult {
    public static ValidationResult valid();
    public static ValidationResult invalid(List<ValidationError> errors);

    public List<ValidationError> errors();
    public boolean isValid();
    public boolean isInvalid();

    /** Human-readable aggregated message; used as the exception message. */
    public String summary();

    /** Returns a copy with every error's path prefixed by `<prefix>`. */
    public ValidationResult withPathPrefix(String prefix);

    /** Merges another result into this one. */
    public ValidationResult merge(ValidationResult other);
}
```

Immutable. The `withPathPrefix` / `merge` helpers make it easy to compose results
when recursing into sub-proxies or list items.

#### `ValidationError` (record)

```java
public record ValidationError(
    String path,          // e.g. "name", "addresses[0].street"
    String message,
    ErrorKind kind,
    Throwable cause       // nullable
) {}
```

#### `ErrorKind` (enum)

```java
public enum ErrorKind {
    MISSING,           // value was null
    UNPARSEABLE,       // getter threw while extracting/parsing the RDF value
    INVALID_SUBPROXY   // nested proxy failed its own validation
}
```

### `InvalidRdfProxyException` changes

Additive: the exception carries the full result.

```java
public class InvalidRdfProxyException extends RuntimeException {
    private final ValidationResult result;

    public InvalidRdfProxyException(ValidationResult result) {
        super(result.summary());
        this.result = result;
    }

    // keep existing String / String+Throwable constructors for back-compat;
    // those synthesize a single-error ValidationResult internally so
    // getResult() is always non-null.

    public ValidationResult getResult();
}
```

### `@Rdf` interface recognition — new method `validationResult()`

Users opt in by declaring either of these on their `@Rdf` interface:

```java
void validate();                        // existing — throws on any error
ValidationResult validationResult();    // new — never throws; returns result
```

The name `validationResult` is fixed, chosen so both variants can coexist on the
same interface without collision (rejected alternatives: same-name return-type
dispatch — can't coexist; any-name dispatch — too implicit).

Recognition lives alongside `isValidate` in `RdfProxyInvocationHandler`:

```java
private boolean isValidationResult(Method method) {
    return method.getName().equals("validationResult")
        && method.getReturnType().equals(ValidationResult.class)
        && method.getParameterCount() == 0;
}
```

## Implementation plan

File: `rdf/src/main/java/org/hypersona/sdk/rdf/proxy/RdfProxyInvocationHandler.java`

### 1. Extract the collecting core

Introduce a new private method:

```java
private ValidationResult collectValidation(Object proxyInstance)
```

that iterates `getDataBindingMethods()` and **accumulates** errors rather than
throwing. Per-binding logic:

- Invoke the getter.
  - If `InvocationTargetException` → add an `UNPARSEABLE` error with the wrapped
    cause; continue to the next binding.
- If the returned value is `null` → add a `MISSING` error; continue.
- If the binding's return type is a proxy (`isProxy`) → recurse via
  `collectValidationFor(Object subproxy, Class<?> type)`; merge with path prefix
  `<bindingName>.`.
- If the binding is a list of proxies (`isProxyList`) → recurse per element;
  merge with prefix `<bindingName>[i].`.
- All other types (literals, IRI/URI, enum, list of those): no recursive
  validation today — same as current behaviour.

### 2. Recurse through sub-proxies via the handler, not reflection

`collectValidationFor(Object subproxy, Class<?> type)`:

- If `subproxy` is a `java.lang.reflect.Proxy` and its handler is an
  `RdfProxyInvocationHandler`, call `handler.collectValidation(subproxy)`
  directly. This preserves causes, avoids a reflective round-trip, and works
  regardless of whether the sub-interface declares `validate()` /
  `validationResult()`.
- Otherwise (non-proxy object, or foreign handler), fall back to the existing
  reflective path: prefer a declared `validationResult()` when present; else a
  declared `void validate()` whose `InvalidRdfProxyException` is caught and
  converted to a single `INVALID_SUBPROXY` error.

This lets `validateSubproxy` / `getValidateMethod` be retired or shrunk to the
fallback path only.

### 3. Rewrite `validate(proxyInstance)` as a thin wrapper

```java
private void validate(Object proxyInstance) {
    var result = collectValidation(proxyInstance);
    if (result.isInvalid()) {
        throw new InvalidRdfProxyException(result);
    }
}
```

### 4. Wire dispatch in `invoke(...)`

Add a branch for the new method, sitting next to the existing `isValidate`
check:

```java
else if (isValidate(method))          { validate(proxyInstance); return null; }
else if (isValidationResult(method))  { return collectValidation(proxyInstance); }
```

## Generator changes (`rdf-generator/`)

File: `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java`

Today the generator emits (around line 140):

```java
// void validate() — default no-op; callers may override for domain validation
default void validate() {
}
```

Note that despite the comment, the proxy handler's `isValidate` check short-circuits
this default body — the built-in validation runs instead. The emit exists so the
method is visible on the interface for callers to invoke.

Add a sibling emit for the new method:

```java
default ValidationResult validationResult() {
    return null; // body never runs — handler intercepts by signature
}
```

The comment in `JavaInterfaceGenerator` should be updated to describe both methods
and explain that the default bodies are never executed (the handler takes over).

### Generator tests

- `JavaInterfaceGeneratorTest` — add an assertion that generated content contains
  `ValidationResult validationResult()` alongside the existing
  `void validate()` check.
- Expected fixtures under `rdf-generator/src/test/resources/expected/` — regenerate
  or hand-edit all affected files (`Person.java`, `Address.java`, `BaseEvent.java`,
  `Meeting.java`, and their `with-setters/` variants) to include the new method
  and the `ValidationResult` import.

## Behaviour change: exception now aggregates all errors

The throwing variant previously failed on the first bad binding. After this
change:

- All bindings are inspected.
- If any are invalid, a single `InvalidRdfProxyException` is thrown; its
  `getResult()` contains every error encountered.
- `getMessage()` (= `result.summary()`) shape will change. Callers matching on
  the exact message string need to migrate — they should switch to
  `getResult()`.

This is explicitly accepted.

## Tests

File: `rdf/src/test/java/org/hypersona/sdk/rdf/proxy/` (extend existing
`RdfReaderTest` and `MutableRdfReaderProxyTest`, or add a dedicated
`ValidationResultTest`).

Cases to cover:

1. `validationResult()` returns `valid` when all bindings populated and parse.
2. Returns `invalid` with a single `MISSING` error for a null-required field.
3. **Aggregates multiple errors** in one result (regression-guard for the new
   collect-all behaviour).
4. Nested proxy: error paths use dotted form (`parent.child`).
5. List of proxies: error paths use indexed form (`items[0].field`,
   `items[2].field`).
6. `UNPARSEABLE` kind is emitted when a getter throws (e.g. malformed integer
   literal), and `cause` is populated.
7. `void validate()` still throws, and the thrown
   `InvalidRdfProxyException.getResult()` matches what `validationResult()`
   returns for the same proxy.
8. Back-compat: interfaces declaring only `void validate()` continue to work
   exactly as before (modulo the aggregated message).

## Rollout

- Single PR in the `rdf/` module; no generator / Quarkus changes required.
- Version: minor bump. No breaking API removal; the only behavioural change is
  exception message aggregation, which is documented in the changelog.

## Open items (none blocking)

- Whether to add a convenience `ValidationResult.throwIfInvalid()` for callers
  that get a result and want to rethrow. Can be added later; not needed for
  this increment.
