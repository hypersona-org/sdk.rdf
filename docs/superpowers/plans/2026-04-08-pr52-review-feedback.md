# PR #52 Review Feedback Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Address all Copilot review feedback on PR #52 (`feat(generator): add generateSetters DSL flag`) — fix the URI/enumeration setter correctness bug, fix the Optional-with-primitive boxing mismatch, restore public constructor compatibility, align setter tests with the full-file comparison convention, and update the public docs.

**Architecture:** The PR introduced `generateSetters` end-to-end through the Gradle DSL, `RdfGenerator`, and `JavaInterfaceGenerator`. The review surfaced one correctness bug (URI/enum setters route to `setLiteral` at runtime because `resolveBaseType` returns `String`), one type-symmetry bug (optional primitives mismatched between getter and setter), two API breakage regressions (constructor signatures), a test-naming contradiction, a test-convention drift (contains-based assertions instead of full-file comparison), and docs that still show the two-arg `RdfGenerator` constructor. The fix centralizes URI/enum handling by making them resolve to `java.net.URI` (which the runtime already dispatches via `setResource`/`getUri`), which naturally aligns getters and setters.

**Tech Stack:** Java 21, JavaPoet for source emission, JUnit 5 + AssertJ for unit tests, Gradle TestKit for plugin functional tests. RDF4J `Model` underneath at runtime. The generator test pattern compares generated output byte-for-byte against fixtures in `rdf-generator/src/test/resources/expected/`.

---

## Scope / Out-of-scope

**In scope:**
- Correctness: URI and `hsd:enumeration` properties must round-trip through setters — generate `java.net.URI` (getters + setters).
- Boxing: optional properties whose base type is a Java primitive (e.g. `int`) must use the boxed form in setters.
- API compatibility: re-add the two public constructors that the PR removed, as `@Deprecated` delegating overloads.
- Test hygiene: rewrite the `SetterGenerationTests` block to compare generated files byte-for-byte against fixtures in `src/test/resources/expected/with-setters/` (matching the existing convention).
- Docs: update `docs/rdf-generator.md` to reflect the new `generateSetters` flag, the three-arg `RdfGenerator` constructor (plus the deprecated two-arg overload), and the URI/enumeration → `java.net.URI` type mapping.

**Out of scope:**
- Generating Java `enum` types from `hsd:Enumeration`. The pragmatic mapping for now is `java.net.URI`; a real enum mapping is tracked separately and should not expand this PR.
- Extending the runtime `RdfProxyInvocationHandler` to introspect ontology metadata at dispatch time. The runtime is already correct for `URI` parameters; the fix stays entirely inside the generator.
- The `Meeting` and `Metadata` shapes in `extended-ontology.ttl` don't use URI or enumeration properties, so their expected fixtures are only updated for the new with-setters variants, not the no-setters variants.

---

## File Structure

**Modified (production code):**
- `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java`
  - `resolveBaseType` — URI and enumeration branches return `ClassName.get(URI.class)` instead of `String`.
  - `generateSetterMethod` — box the param type when `!prop.isRequired()` and single-valued.
  - Add `JavaInterfaceGenerator(String packageName)` `@Deprecated` overload delegating with `generateSetters=false`.
- `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/RdfGenerator.java`
  - Add `RdfGenerator(String packageName, boolean generateJsonLdContexts)` `@Deprecated` overload delegating with `generateSetters=false`.
- `docs/rdf-generator.md` — documentation updates (flag, constructor, type table, Person example).

**Modified (test fixtures — no-setters baseline, driven by the URI type correctness fix):**
- `rdf-generator/src/test/resources/expected/Person.java` — `status()` becomes `URI status()`; `employer()` becomes `Optional<URI> employer()`; imports updated.
- `rdf-generator/src/test/resources/expected/BaseEvent.java` — `priority()` becomes `Optional<URI> priority()`; imports updated.
- `expected/Address.java` and `expected/Meeting.java` are unchanged (they contain no URI/enumeration properties).

**Created (test fixtures — with-setters variants, full-file comparison baselines):**
- `rdf-generator/src/test/resources/expected/with-setters/Person.java`
- `rdf-generator/src/test/resources/expected/with-setters/Address.java`
- `rdf-generator/src/test/resources/expected/with-setters/BaseEvent.java`
- `rdf-generator/src/test/resources/expected/with-setters/Meeting.java`

**Modified (tests):**
- `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java` — rewrite the `SetterGenerationTests` nested class to use full-file fixture comparison. Helper method `expectedWithSetters(String)` loads from `/expected/with-setters/<file>`.
- `rdf-generator-gradle/src/functionalTest/java/org/hypersona/sdk/rdf/generator/gradle/RdfGeneratorPluginFunctionalTest.java` — update the two setter-specific functional tests so they continue to assert behavior (the `contains("void setAge(Integer age)")` assertion is already correct; only the `contains("String name()")` assertion on a URI/enum needs checking — Person.name is `xsd:string`, so it remains `String`, no change required). Verify no assertion references the old `status()`/`employer()` return types.

**Unchanged but verified:**
- `rdf/src/main/java/org/hypersona/sdk/rdf/proxy/RdfProxyInvocationHandler.java` — the runtime already dispatches `URI`-typed setter arguments to `setResource` (line 273–274). No change needed; verify.
- `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/RdfGeneratorTest.java` — already passes `generateSetters=false`, remains valid.

---

## Task 1: Verify runtime already handles `URI` setters via `setResource`

**Goal:** Lock in the assumption that makes Task 2 correct.

**Files:**
- Read: `rdf/src/main/java/org/hypersona/sdk/rdf/proxy/RdfProxyInvocationHandler.java:254-309`

- [ ] **Step 1: Read the runtime setter dispatch**

Open `RdfProxyInvocationHandler.java` at method `setFromPredicate` (around line 254). Confirm that the branch at line 273–274 dispatches `URI` instances to `setResource`, and that the list branch at line 303–306 dispatches `URI` list items via `vf.createIRI(uriItem.toString())`. No code changes — this task is verification only.

- [ ] **Step 2: Confirm `getUri` exists in `InvocationHandlerUtils`**

Open `rdf/src/main/java/org/hypersona/sdk/rdf/proxy/InvocationHandlerUtils.java` and confirm the presence of `getUri(...)` and `getUris(...)` helpers. These back the getter side for `URI`-typed proxy methods. No code changes.

- [ ] **Step 3: No commit**

This is a read-only verification task. Move on to Task 2.

---

## Task 2: Fix URI/enumeration base type in `JavaInterfaceGenerator`

**Goal:** Make URI and `hsd:enumeration` properties generate `java.net.URI` (instead of `String`) as their base type, so both getters and setters naturally use RDF resources at runtime.

**Files:**
- Modify: `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java:178-200`

- [ ] **Step 1: Read existing `resolveBaseType`**

Open the file and re-read lines 178–200 to make sure the edit target matches exactly.

- [ ] **Step 2: Update imports**

Add `import java.net.URI;` near the top of `JavaInterfaceGenerator.java` alongside the existing imports (after `java.nio.file.Path`):

```java
import java.net.URI;
import java.nio.file.Path;
import java.time.OffsetDateTime;
```

- [ ] **Step 3: Change `resolveBaseType` URI and enumeration branches**

Replace the two `return TypeName.get(String.class);` lines inside the `isUri()` and `isEnumeration()` branches with `return ClassName.get(URI.class);`.

```java
private TypeName resolveBaseType(HsdPropertyDef prop, Map<String, HsdShape> shapeIndex) {
    if (prop.isUri()) {
        return ClassName.get(URI.class);
    }

    if (prop.isEnumeration()) {
        return ClassName.get(URI.class);
    }

    if (prop.isNestedShape()) {
        var refShape = shapeIndex.get(prop.nodeShapeRef().orElse(null));
        if (refShape != null) {
            return ClassName.get(packageName, refShape.name());
        }
        return TypeName.get(String.class);
    }

    if (prop.isLiteral()) {
        return XSD_TYPE_MAP.getOrDefault(prop.datatype().orElse(null), TypeName.get(String.class));
    }

    return TypeName.get(String.class);
}
```

- [ ] **Step 4: Update `expected/Person.java`**

The `status` property (`hsd:enumeration`) and `employer` property (`hsd:uri`) both become `URI`-typed. The existing `String name()`, `Optional<Integer> age()`, `List<String> emails()`, and `Optional<Address> address()` stay the same.

Replace `rdf-generator/src/test/resources/expected/Person.java` with:

```java
package com.example.domain;

import java.lang.Integer;
import java.lang.String;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.hypersona.sdk.rdf.proxy.annotations.Id;
import org.hypersona.sdk.rdf.proxy.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.proxy.annotations.Predicate;
import org.hypersona.sdk.rdf.proxy.annotations.Rdf;
import org.hypersona.sdk.rdf.proxy.annotations.Type;

@Rdf
@Type("https://example.org/ontology#Person")
@JsonLdContext("https://example.org/contexts/person.jsonld")
public interface Person {
    @Id
    String getId();

    @Predicate("https://example.org/ontology#name")
    String name();

    @Predicate("https://example.org/ontology#age")
    Optional<Integer> age();

    @Predicate("https://example.org/ontology#email")
    List<String> emails();

    @Predicate("https://example.org/ontology#address")
    Optional<Address> address();

    @Predicate("https://example.org/ontology#status")
    URI status();

    @Predicate("https://example.org/ontology#employer")
    Optional<URI> employer();

    default void validate() {
    }
}
```

- [ ] **Step 5: Update `expected/BaseEvent.java`**

The `priority` property (`hsd:enumeration`) becomes `Optional<URI>`. `title`, `startedAt`, and `active` stay the same.

Replace `rdf-generator/src/test/resources/expected/BaseEvent.java` with:

```java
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

    default void validate() {
    }
}
```

> **Import-ordering note:** JavaPoet emits imports alphabetically grouped by package. The expected order is `java.lang.*`, `java.net.*`, `java.time.*`, `java.util.*`, then `org.hypersona.*`. If the test diff shows a different order after regeneration, match what JavaPoet produces — JavaPoet is deterministic.

- [ ] **Step 6: Run the unit tests**

```bash
./gradlew :rdf-generator:test --tests "org.hypersona.sdk.rdf.generator.JavaInterfaceGeneratorTest"
```

Expected: `generatesPersonInterface`, `generatesAddressInterface`, `generatesInterfaceWithInheritance`, `generatesBaseEventWithMultipleContextsAndDateTimeAndBoolean` all PASS. The `SetterGenerationTests` nested class will still pass because they use `contains()` — we'll rewrite them in Task 5. If Person or BaseEvent diff, reconcile the imports block first (JavaPoet ordering) and re-run.

- [ ] **Step 7: Commit**

```bash
git add rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java \
        rdf-generator/src/test/resources/expected/Person.java \
        rdf-generator/src/test/resources/expected/BaseEvent.java
git commit -m "$(cat <<'EOF'
fix(generator): emit java.net.URI for hsd:uri and hsd:enumeration properties

String-typed setters for URI/enumeration predicates route through
setLiteral() at runtime, producing literal triples instead of the
expected IRI references and breaking round-tripping. Generating
java.net.URI aligns getters and setters with the runtime dispatch
in RdfProxyInvocationHandler, which already treats URI parameters
as RDF resources.
EOF
)"
```

---

## Task 3: Box optional-primitive setter parameters

**Goal:** For single-valued, optional properties whose base type is a Java primitive (e.g. `xsd:int` → `int`), the setter parameter must be the boxed form so it can represent "unset" (null) and match the `Optional<T>` getter.

**Files:**
- Modify: `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java:160-176`

- [ ] **Step 1: Replace `generateSetterMethod` body**

```java
private MethodSpec generateSetterMethod(HsdPropertyDef prop, String pathIri,
                                         Map<String, HsdShape> shapeIndex) {
    var baseType = resolveBaseType(prop, shapeIndex);
    TypeName paramType;
    if (prop.isMultiValued()) {
        paramType = ParameterizedTypeName.get(ClassName.get(List.class), baseType.box());
    } else if (!prop.isRequired()) {
        paramType = baseType.box();
    } else {
        paramType = baseType;
    }
    var name = prop.name();
    var setterName = "set" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    return MethodSpec.methodBuilder(setterName)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .addAnnotation(AnnotationSpec.builder(PREDICATE_ANNOTATION)
                    .addMember("value", "$S", pathIri)
                    .build())
            .returns(void.class)
            .addParameter(paramType, name)
            .build();
}
```

- [ ] **Step 2: Commit**

```bash
git add rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java
git commit -m "fix(generator): box optional-primitive setter parameters"
```

> No standalone test run in this task — Task 5 rewrites the setter tests with full-file comparisons that will cover this behavior (Person.age is `xsd:integer`, which already boxes; the fixture-diff in Task 5 exercises the optional boxing path end-to-end when combined with Task 2's URI changes).

---

## Task 4: Restore public constructor overloads for backward compatibility

**Goal:** Re-add the pre-PR public constructors as `@Deprecated` delegating overloads on both `JavaInterfaceGenerator` and `RdfGenerator` so external callers compiled against 2.1.x continue to work.

**Files:**
- Modify: `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java:45-48`
- Modify: `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/RdfGenerator.java:22-27`

- [ ] **Step 1: Add deprecated overload to `JavaInterfaceGenerator`**

Insert immediately after the existing two-arg constructor:

```java
public JavaInterfaceGenerator(String packageName, boolean generateSetters) {
    this.packageName = packageName;
    this.generateSetters = generateSetters;
}

/**
 * @deprecated use {@link #JavaInterfaceGenerator(String, boolean)} instead. This overload
 * exists to preserve source and binary compatibility with 2.1.x callers that never enabled
 * setter generation. It delegates with {@code generateSetters = false}.
 */
@Deprecated(since = "2.2.0", forRemoval = false)
public JavaInterfaceGenerator(String packageName) {
    this(packageName, false);
}
```

- [ ] **Step 2: Add deprecated overload to `RdfGenerator`**

Insert immediately after the existing three-arg constructor:

```java
public RdfGenerator(String packageName, boolean generateJsonLdContexts, boolean generateSetters) {
    this.parser = new OntologyParser();
    this.interfaceGenerator = new JavaInterfaceGenerator(packageName, generateSetters);
    this.contextGenerator = new JsonLdContextGenerator();
    this.generateJsonLdContexts = generateJsonLdContexts;
}

/**
 * @deprecated use {@link #RdfGenerator(String, boolean, boolean)} instead. This overload
 * preserves source and binary compatibility with 2.1.x callers that never enabled setter
 * generation. It delegates with {@code generateSetters = false}.
 */
@Deprecated(since = "2.2.0", forRemoval = false)
public RdfGenerator(String packageName, boolean generateJsonLdContexts) {
    this(packageName, generateJsonLdContexts, false);
}
```

- [ ] **Step 3: Add a unit test for the deprecated `JavaInterfaceGenerator` overload**

Append to `JavaInterfaceGeneratorTest` (outside any nested class, near the existing top-level tests):

```java
@Test
@SuppressWarnings("deprecation")
void deprecatedSingleArgConstructorDefaultsToNoSetters(@TempDir Path tempDir) throws IOException {
    var legacyGenerator = new JavaInterfaceGenerator(PACKAGE);
    legacyGenerator.generate(ontology, tempDir);
    var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
    assertThat(actual).isEqualTo(expectedResource("Person.java"));
}
```

- [ ] **Step 4: Add a unit test for the deprecated `RdfGenerator` overload**

Append to `RdfGeneratorTest`:

```java
@Test
@SuppressWarnings("deprecation")
void deprecatedTwoArgConstructorDefaultsToNoSetters(@TempDir Path tempDir) throws IOException {
    var legacyGenerator = new RdfGenerator(PACKAGE, false);
    var sourceDir = Path.of(Objects.requireNonNull(
            getClass().getResource("/")).toURI()).resolve("../../src/test/resources").normalize();
    // Reuse the same source resolution style the existing tests use; if the existing
    // RdfGeneratorTest has a helper for source dir resolution, call it instead.
    var outputDir = tempDir.resolve("out");
    Files.createDirectories(outputDir);
    legacyGenerator.generate(sourceDir, outputDir, outputDir);
    assertThat(outputDir.resolve("com/example/domain/Person.java")).exists();
}
```

> **Adjustment note:** If `RdfGeneratorTest` already has a helper that locates the sample ontology directory, use it instead of the snippet above. The key assertion is that the deprecated constructor runs end-to-end without throwing and produces the expected Person.java file.

- [ ] **Step 5: Run the tests**

```bash
./gradlew :rdf-generator:test
```

Expected: all tests PASS.

- [ ] **Step 6: Commit**

```bash
git add rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java \
        rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/RdfGenerator.java \
        rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java \
        rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/RdfGeneratorTest.java
git commit -m "$(cat <<'EOF'
feat(generator): restore pre-2.2 constructor overloads as deprecated

Re-adds the two-arg RdfGenerator(String, boolean) and single-arg
JavaInterfaceGenerator(String) public constructors that the
generateSetters change removed. They delegate to the new forms with
generateSetters=false, preserving source and binary compatibility
for 2.1.x callers.
EOF
)"
```

---

## Task 5: Rewrite setter tests with full-file fixture comparison

**Goal:** Replace the `contains()`-based assertions in `SetterGenerationTests` with byte-for-byte comparisons against new fixtures in `expected/with-setters/`, matching the existing convention used by the no-setters tests. This also provides implicit regression coverage for URI/enumeration and optional-primitive setters (via the Person fixture).

**Files:**
- Create: `rdf-generator/src/test/resources/expected/with-setters/Person.java`
- Create: `rdf-generator/src/test/resources/expected/with-setters/Address.java`
- Create: `rdf-generator/src/test/resources/expected/with-setters/BaseEvent.java`
- Create: `rdf-generator/src/test/resources/expected/with-setters/Meeting.java`
- Modify: `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java` (rewrite `SetterGenerationTests`)

> **Fixture-generation workflow (recommended):** Because JavaPoet controls import ordering, whitespace, and formatting, the easiest way to author the fixtures below correctly is to temporarily generate them from a scratch test, then paste the output into the files. The contents listed here reflect the expected deterministic JavaPoet output based on the current emitter. If a diff appears, reconcile by copying the actual generated output.

- [ ] **Step 1: Create `expected/with-setters/Person.java`**

```java
package com.example.domain;

import java.lang.Integer;
import java.lang.String;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.hypersona.sdk.rdf.proxy.annotations.Id;
import org.hypersona.sdk.rdf.proxy.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.proxy.annotations.Predicate;
import org.hypersona.sdk.rdf.proxy.annotations.Rdf;
import org.hypersona.sdk.rdf.proxy.annotations.Type;

@Rdf
@Type("https://example.org/ontology#Person")
@JsonLdContext("https://example.org/contexts/person.jsonld")
public interface Person {
    @Id
    String getId();

    @Predicate("https://example.org/ontology#name")
    String name();

    @Predicate("https://example.org/ontology#age")
    Optional<Integer> age();

    @Predicate("https://example.org/ontology#email")
    List<String> emails();

    @Predicate("https://example.org/ontology#address")
    Optional<Address> address();

    @Predicate("https://example.org/ontology#status")
    URI status();

    @Predicate("https://example.org/ontology#employer")
    Optional<URI> employer();

    @Predicate("https://example.org/ontology#name")
    void setName(String name);

    @Predicate("https://example.org/ontology#age")
    void setAge(Integer age);

    @Predicate("https://example.org/ontology#email")
    void setEmails(List<String> emails);

    @Predicate("https://example.org/ontology#address")
    void setAddress(Address address);

    @Predicate("https://example.org/ontology#status")
    void setStatus(URI status);

    @Predicate("https://example.org/ontology#employer")
    void setEmployer(URI employer);

    default void validate() {
    }
}
```

- [ ] **Step 2: Create `expected/with-setters/Address.java`**

```java
package com.example.domain;

import java.lang.String;
import org.hypersona.sdk.rdf.proxy.annotations.Id;
import org.hypersona.sdk.rdf.proxy.annotations.Predicate;
import org.hypersona.sdk.rdf.proxy.annotations.Rdf;
import org.hypersona.sdk.rdf.proxy.annotations.Type;

@Rdf
@Type("https://example.org/ontology#Address")
public interface Address {
    @Id
    String getId();

    @Predicate("https://example.org/ontology#street")
    String street();

    @Predicate("https://example.org/ontology#city")
    String city();

    @Predicate("https://example.org/ontology#street")
    void setStreet(String street);

    @Predicate("https://example.org/ontology#city")
    void setCity(String city);

    default void validate() {
    }
}
```

- [ ] **Step 3: Create `expected/with-setters/BaseEvent.java`**

```java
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
```

- [ ] **Step 4: Create `expected/with-setters/Meeting.java`**

Meeting's own properties are `organizer` (required String), `attendees` (multi-valued String), and `venue` (unknown-shape nested, falls back to String). Inherited `title` from `BaseEvent` must NOT appear as a setter in `Meeting` — this is the pre-existing constraint (setters scoped to own shape properties only), and this fixture locks it in.

```java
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
```

- [ ] **Step 5: Rewrite `SetterGenerationTests` to use fixture comparison**

Replace the entire `SetterGenerationTests` nested class in `JavaInterfaceGeneratorTest.java` with:

```java
@Nested
class SetterGenerationTests {

    private JavaInterfaceGenerator mutableGenerator;
    private ParsedOntology extendedOntology;

    @BeforeEach
    void setUpMutable() throws IOException {
        mutableGenerator = new JavaInterfaceGenerator(PACKAGE, true);
        var parser = new OntologyParser();
        try (var in = getClass().getResourceAsStream("/extended-ontology.ttl")) {
            extendedOntology = parser.parse(in, RDFFormat.TURTLE, "https://example.org/");
        }
    }

    @Test
    void settersDisabledFlagProducesNoSetters(@TempDir Path tempDir) throws IOException {
        generator.generate(ontology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
        assertThat(actual).isEqualTo(expectedResource("Person.java"));
    }

    @Test
    void settersEnabledForPersonMatchesFixture(@TempDir Path tempDir) throws IOException {
        mutableGenerator.generate(ontology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
        assertThat(actual).isEqualTo(expectedWithSetters("Person.java"));
    }

    @Test
    void settersEnabledForAddressMatchesFixture(@TempDir Path tempDir) throws IOException {
        mutableGenerator.generate(ontology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Address.java"));
        assertThat(actual).isEqualTo(expectedWithSetters("Address.java"));
    }

    @Test
    void settersEnabledForBaseEventMatchesFixture(@TempDir Path tempDir) throws IOException {
        mutableGenerator.generate(extendedOntology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/BaseEvent.java"));
        assertThat(actual).isEqualTo(expectedWithSetters("BaseEvent.java"));
    }

    @Test
    void settersEnabledForMeetingMatchesFixtureAndDoesNotInheritSetters(@TempDir Path tempDir) throws IOException {
        mutableGenerator.generate(extendedOntology, tempDir);
        var actual = Files.readString(tempDir.resolve("com/example/domain/Meeting.java"));
        assertThat(actual).isEqualTo(expectedWithSetters("Meeting.java"));
    }
}
```

- [ ] **Step 6: Add the `expectedWithSetters` helper**

Add to the bottom of `JavaInterfaceGeneratorTest`, next to `expectedResource`:

```java
private String expectedWithSetters(String fileName) throws IOException {
    try (var in = getClass().getResourceAsStream("/expected/with-setters/" + fileName)) {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
}
```

- [ ] **Step 7: Run the unit tests**

```bash
./gradlew :rdf-generator:test --tests "org.hypersona.sdk.rdf.generator.JavaInterfaceGeneratorTest"
```

Expected: all tests PASS. If any fixture diffs fail, the actual JavaPoet output is the source of truth — overwrite the fixture file with the actual generated text (after visually confirming it's semantically what the plan specifies: setters present, URI types for status/employer/priority, inherited title not setterized in Meeting, Integer boxing for setAge).

- [ ] **Step 8: Commit**

```bash
git add rdf-generator/src/test/resources/expected/with-setters/ \
        rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java
git commit -m "$(cat <<'EOF'
test(generator): compare setter-generation output against full file fixtures

Replaces the contains()-based assertions in SetterGenerationTests
with byte-for-byte comparison against fixtures under
expected/with-setters/, matching the convention used by the
existing no-setters tests. The Person fixture locks in URI typing
for hsd:uri and hsd:enumeration properties; the Meeting fixture
locks in the "inherited properties don't re-emit setters" rule.
EOF
)"
```

---

## Task 6: Update the Gradle functional test if needed

**Goal:** Make sure the plugin functional tests still pass after the type changes and don't assert on any now-stale types.

**Files:**
- Modify (if needed): `rdf-generator-gradle/src/functionalTest/java/org/hypersona/sdk/rdf/generator/gradle/RdfGeneratorPluginFunctionalTest.java`

- [ ] **Step 1: Search for assertions that may be affected**

Grep for assertions referencing `status`, `employer`, or `priority` in the functional test. The current file does not reference them (only `name`, `age`), so no change is expected.

```bash
grep -n "status\|employer\|priority" rdf-generator-gradle/src/functionalTest/java/org/hypersona/sdk/rdf/generator/gradle/RdfGeneratorPluginFunctionalTest.java
```

Expected: no matches.

- [ ] **Step 2: Run the functional tests**

```bash
./gradlew :rdf-generator-gradle:functionalTest
```

Expected: all functional tests PASS.

- [ ] **Step 3: No commit if no file changes**

If the grep returns no matches and the functional tests pass, skip the commit for this task.

---

## Task 7: Update `docs/rdf-generator.md`

**Goal:** Bring the docs in sync with the new `generateSetters` flag, the three-arg `RdfGenerator` constructor (with the deprecated two-arg overload noted), and the URI/enumeration → `java.net.URI` type mapping.

**Files:**
- Modify: `docs/rdf-generator.md`

- [ ] **Step 1: Update the Gradle DSL example (line 24–30)**

Replace the `rdfGenerator { ... }` block in the Gradle Plugin section with:

```kotlin
rdfGenerator {
    sourceDir = file("src/main/ontology")
    outputDir = layout.buildDirectory.dir("generated/sources/rdf")
    contextDir = layout.buildDirectory.dir("generated/resources/rdf")
    generateJsonLdContext = true
    generateSetters = false          // opt in to emit setter methods alongside getters
    defaultPackage = "com.example.domain"
}
```

- [ ] **Step 2: Update the programmatic usage example (line 43–49)**

Replace the Programmatic Usage code block with:

```java
// Current (2.2.0+) — three-arg form with explicit setter generation flag
var generator = new RdfGenerator("com.example.domain", true, false);
DomainModel model = generator.generate(
    Path.of("src/main/ontology"),
    Path.of("build/generated/sources/rdf"),
    Path.of("build/generated/resources/rdf")
);

// Legacy two-arg form still works (delegates with generateSetters=false),
// but is @Deprecated since 2.2.0.
```

- [ ] **Step 3: Extend the type mapping table**

Add two rows to the "XSD Datatype to Java" table (after `xsd:boolean`):

```markdown
### Non-literal property types

| Property flag | Java Type |
|---------------|-----------|
| `hsd:uri true` | `java.net.URI` |
| `hsd:enumeration <Enum>` | `java.net.URI` (enum members are emitted as their IRIs) |
```

- [ ] **Step 4: Document the setter generation mode**

Add a new section after "Cardinality to Return Type":

```markdown
### Setter Generation

When `generateSetters = true` (Gradle) or when constructing `RdfGenerator` with the third argument set to `true`, the generator emits a `void setXxx(...)` method alongside each getter, sharing the same `@Predicate` IRI:

- Single-valued required properties → `void setXxx(T value)`
- Single-valued optional properties → `void setXxx(T value)` (boxed if the base type is a primitive, so the setter can accept `null`)
- Multi-valued properties → `void setXxx(List<T> values)`
- `hsd:uri` and `hsd:enumeration` properties → `void setXxx(URI value)` (the mutable proxy runtime dispatches `URI` parameters to `setResource`, producing RDF IRI references)
- Inherited properties are **not** re-emitted as setters on child shapes; each shape is responsible for its own properties only.

The generated setters target the mutable proxy runtime (`RdfReader.asMutable(...)`). They are no-ops on read-only proxies.
```

- [ ] **Step 5: Update the Person.java example output (around line 159–187)**

Replace the example with a snippet that reflects the current emitter (import of `java.net.URI` is only required if the example Person has URI/enum properties; the example in docs uses only string/integer properties, so no URI import needed). Check that the example output block still matches a run of the generator against the provided Turtle. If it already matches, no change is needed. If not, update it.

- [ ] **Step 6: Commit**

```bash
git add docs/rdf-generator.md
git commit -m "docs(generator): document generateSetters flag and URI type mapping"
```

---

## Task 8: Full build verification

**Goal:** Confirm nothing else broke.

- [ ] **Step 1: Run the full build**

```bash
./gradlew build
```

Expected: BUILD SUCCESSFUL. All modules compile, all tests pass, SonarQube quality gate inputs are clean.

- [ ] **Step 2: Push and wait for CI**

```bash
git push
```

Monitor CI on `feat/generator-setter-support`. The SonarQube and Codecov checks should continue to pass (they were already green on the prior commit).

- [ ] **Step 3: Reply to review comments on the PR**

Once CI is green, leave a reply on each of the four Copilot review comments on the PR referencing the commit that addresses it. Use `gh api` or the web UI:

- Comment on `generateSetterMethod` primitive boxing → Task 3 commit
- Comment on `JavaInterfaceGenerator` constructor → Task 4 commit
- Comment on `RdfGenerator` constructor → Task 4 commit
- Comment on `nonMutableShapeGeneratesNoSetters` test name → Task 5 commit (test replaced entirely)

Also leave a top-level reply addressing the summary review, pointing to the URI/enumeration correctness fix (Task 2 commit) and the docs update (Task 7 commit).

- [ ] **Step 4: No further commit**

Task 8 is verification and PR communication only.

---

## Self-Review Checklist

- **Spec coverage:**
  - URI/enum correctness → Task 2 ✔
  - Optional-primitive boxing → Task 3 ✔
  - `RdfGenerator` constructor API compat → Task 4 ✔
  - `JavaInterfaceGenerator` constructor API compat → Task 4 ✔
  - Test-name contradiction → Task 5 (tests rewritten; contradictory test removed) ✔
  - Test convention (full-file comparison) → Task 5 ✔
  - URI/enum setter test coverage → Task 5 (Person fixture covers both) ✔
  - Docs update → Task 7 ✔
  - Docs still showing two-arg constructor → Task 7 Step 2 ✔
- **Placeholders:** none — every code step has the complete replacement code.
- **Type consistency:** `URI` resolves to `java.net.URI` everywhere; `ClassName.get(URI.class)` used at the JavaPoet API; `baseType.box()` used in the setter param path; `@Deprecated(since = "2.2.0", forRemoval = false)` on both overloads.
- **Fixture determinism:** JavaPoet import ordering is the one risk. Step 7 in Task 5 explicitly says "the actual generated output is the source of truth" to absorb any minor ordering or whitespace drift from the hand-written fixture text.