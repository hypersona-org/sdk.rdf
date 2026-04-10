# Generator Setter Support Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Extend the `rdf-generator` to generate setter methods alongside getters so that `@Rdf` interfaces produced by the generator support the write/mutation side of the proxy API.

**Architecture:** Add an `hsd:mutable` boolean flag to the `hsd:` vocabulary; expose it on `HsdShape`; update `JavaInterfaceGenerator` to emit `void setXxx(T value)` / `void setXxx(List<T> values)` methods when the flag is set. The same `@Predicate` annotation used on the getter is placed on the setter — this is how the `MutableRdfReader` proxy dispatch already works.

**Tech Stack:** Java 21, JavaPoet, RDF4J, JUnit 5 + AssertJ, Turtle ontology syntax.

---

## File Map

| Action | File |
|--------|------|
| Modify | `rdf-generator-vocabulary/src/main/java/org/hypersona/sdk/rdf/generator/vocabulary/HsdVocabulary.java` |
| Modify | `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/ontology/HsdShape.java` |
| Modify | `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java` |
| Modify | `rdf-generator/src/test/resources/sample-ontology.ttl` |
| Modify | `rdf-generator/src/test/resources/expected/Person.java` |
| Modify | `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java` |

---

## Task 1: Add `hsd:mutable` to the Vocabulary

**Files:**
- Modify: `rdf-generator-vocabulary/src/main/java/org/hypersona/sdk/rdf/generator/vocabulary/HsdVocabulary.java`

- [ ] **Step 1: Add the constant**

In `HsdVocabulary.java`, add after the `EXTENDS` constant (inside the Shape properties section):

```java
/** Whether a shape should generate setter methods (default: false). */
public static final String MUTABLE = NAMESPACE + "mutable";
```

- [ ] **Step 2: Build and verify**

```bash
./gradlew :rdf-generator-vocabulary:build
```
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add rdf-generator-vocabulary/src/main/java/org/hypersona/sdk/rdf/generator/vocabulary/HsdVocabulary.java
git commit -m "feat(vocabulary): add hsd:mutable property constant"
```

---

## Task 2: Expose `mutable()` on `HsdShape`

**Files:**
- Modify: `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/ontology/HsdShape.java`

- [ ] **Step 1: Write the failing test**

Add to `JavaInterfaceGeneratorTest` (inside the existing class, not nested):

```java
@Test
void immutableShapeDoesNotGenerateSetters(@TempDir Path tempDir) throws IOException {
    generator.generate(ontology, tempDir);
    var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
    // Person is not yet marked mutable — confirm no setters
    assertThat(actual).doesNotContain("void set");
}
```

- [ ] **Step 2: Run test to verify it passes already (baseline)**

```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest.immutableShapeDoesNotGenerateSetters"
```
Expected: PASS — confirms current generated interfaces have no setters.

- [ ] **Step 3: Add `mutable()` to `HsdShape`**

In `HsdShape.java`, add after the `extendsShape()` method:

```java
@Predicate(HsdVocabulary.MUTABLE)
Optional<Boolean> mutable();

default boolean isMutable() {
    return mutable().orElse(false);
}
```

- [ ] **Step 4: Build**

```bash
./gradlew :rdf-generator:build
```
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/ontology/HsdShape.java \
        rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java
git commit -m "feat(generator): expose hsd:mutable flag on HsdShape"
```

---

## Task 3: Generate Setter Methods in `JavaInterfaceGenerator`

**Files:**
- Modify: `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java`
- Modify: `rdf-generator/src/test/resources/sample-ontology.ttl`
- Modify: `rdf-generator/src/test/resources/expected/Person.java`
- Modify: `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java`

- [ ] **Step 1: Mark `PersonShape` as mutable in the test ontology**

In `rdf-generator/src/test/resources/sample-ontology.ttl`, add `hsd:mutable true` to the `PersonShape` definition. The file already has a prefix `hsd: <https://hypersona.org/sdk/domain#>`. Add the triple inside the PersonShape block:

```turtle
ex:PersonShape
    a hsd:Shape ;
    hsd:targetClass ex:Person ;
    hsd:mutable true ;
    hsd:jsonLdContext "https://example.org/contexts/person.jsonld" ;
    hsd:property ex:nameProp, ex:ageProp, ex:emailProp, ex:addressProp, ex:statusProp, ex:employerProp .
```

(Check the current TTL to preserve exact existing triples — only add `hsd:mutable true ;`.)

- [ ] **Step 2: Write the failing test**

Add to `JavaInterfaceGeneratorTest`:

```java
@Test
void mutableShapeGeneratesSetters(@TempDir Path tempDir) throws IOException {
    generator.generate(ontology, tempDir);
    var actual = Files.readString(tempDir.resolve("com/example/domain/Person.java"));
    assertThat(actual).isEqualTo(expectedResource("Person.java"));
}
```

- [ ] **Step 3: Run test to verify it fails**

```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest.mutableShapeGeneratesSetters"
```
Expected: FAIL — `Person.java` does not yet contain setters.

- [ ] **Step 4: Implement setter generation in `JavaInterfaceGenerator`**

In `generateInterface()`, after the loop that generates property methods, add a new loop when the shape is mutable:

```java
// Setter methods (only when shape is marked hsd:mutable)
if (shape.isMutable()) {
    for (var prop : shape.properties()) {
        prop.pathIri().ifPresent(path ->
                interfaceBuilder.addMethod(generateSetterMethod(prop, path, shapeIndex)));
    }
}
```

Add the `generateSetterMethod` private method after `generatePropertyMethod`:

```java
private MethodSpec generateSetterMethod(HsdPropertyDef prop, String pathIri,
                                         Map<String, HsdShape> shapeIndex) {
    var baseType = resolveBaseType(prop, shapeIndex);
    TypeName paramType = prop.isMultiValued()
            ? ParameterizedTypeName.get(ClassName.get(List.class), baseType.box())
            : baseType;

    var setterName = "set" + Character.toUpperCase(prop.name().charAt(0)) + prop.name().substring(1);

    return MethodSpec.methodBuilder(setterName)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .addAnnotation(AnnotationSpec.builder(PREDICATE_ANNOTATION)
                    .addMember("value", "$S", pathIri)
                    .build())
            .returns(void.class)
            .addParameter(paramType, prop.name())
            .build();
}
```

- [ ] **Step 5: Update the expected `Person.java` resource**

Replace `rdf-generator/src/test/resources/expected/Person.java` with the new expected content that includes setters. Place setters immediately after the getter for each property, in the same order, keeping everything else identical:

```java
package com.example.domain;

import java.lang.Integer;
import java.lang.String;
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
    String status();

    @Predicate("https://example.org/ontology#employer")
    Optional<String> employer();

    @Predicate("https://example.org/ontology#name")
    void setName(String name);

    @Predicate("https://example.org/ontology#age")
    void setAge(Integer age);

    @Predicate("https://example.org/ontology#email")
    void setEmails(List<String> emails);

    @Predicate("https://example.org/ontology#address")
    void setAddress(Address address);

    @Predicate("https://example.org/ontology#status")
    void setStatus(String status);

    @Predicate("https://example.org/ontology#employer")
    void setEmployer(String employer);

    default void validate() {
    }
}
```

> **Note:** The exact formatting (blank lines, import order) is controlled by JavaPoet. Run the test once, capture the actual output, and update the expected file to match exactly. The structure above shows the intent; adjust whitespace/import ordering to match what JavaPoet produces.

- [ ] **Step 6: Run the test**

```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest.mutableShapeGeneratesSetters"
```
Expected: PASS

If the test fails due to formatting differences (import order, blank lines), capture the actual output:
```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest.mutableShapeGeneratesSetters" --info 2>&1 | grep -A 200 "expected:"
```
Update `expected/Person.java` to exactly match JavaPoet's output, then re-run until PASS.

- [ ] **Step 7: Run all generator tests**

```bash
./gradlew :rdf-generator:test
```
Expected: All tests PASS (including `generatesPersonInterface` which now validates the updated `Person.java`).

- [ ] **Step 8: Commit**

```bash
git add rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGenerator.java \
        rdf-generator/src/test/resources/sample-ontology.ttl \
        rdf-generator/src/test/resources/expected/Person.java \
        rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java
git commit -m "feat(generator): generate setter methods for hsd:mutable shapes"
```

---

## Task 4: Test That Non-Mutable Shapes Still Produce No Setters

**Files:**
- Modify: `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java`

- [ ] **Step 1: Add test for immutable shape (Address)**

Add to `JavaInterfaceGeneratorTest`:

```java
@Test
void immutableShapeDoesNotGenerateSetters(@TempDir Path tempDir) throws IOException {
    generator.generate(ontology, tempDir);
    var actual = Files.readString(tempDir.resolve("com/example/domain/Address.java"));
    assertThat(actual).doesNotContain("void set");
}
```

- [ ] **Step 2: Run**

```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest.immutableShapeDoesNotGenerateSetters"
```
Expected: PASS — `Address` is not mutable so has no setters.

- [ ] **Step 3: Also assert Address expected file is unchanged**

Verify the existing `generatesAddressInterface` test still passes:

```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest.generatesAddressInterface"
```
Expected: PASS

- [ ] **Step 4: Commit**

```bash
git add rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java
git commit -m "test(generator): assert immutable shapes produce no setters"
```

---

## Task 5: Test Mutable Shape in Extended Ontology

**Files:**
- Modify: `rdf-generator/src/test/resources/extended-ontology.ttl`
- Create: `rdf-generator/src/test/resources/expected/Meeting.java` (update existing)
- Modify: `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java`

This task validates that setter generation also works for shapes with inheritance.

- [ ] **Step 1: Mark `MeetingShape` as mutable in the extended ontology**

In `rdf-generator/src/test/resources/extended-ontology.ttl`, add `hsd:mutable true ;` to the `MeetingShape` block (preserve all existing triples).

- [ ] **Step 2: Write the failing test**

Add to the `ExtendedOntologyTests` nested class:

```java
@Test
void mutableInheritedShapeGeneratesSetters(@TempDir Path tempDir) throws IOException {
    generator.generate(extendedOntology, tempDir);
    var actual = Files.readString(tempDir.resolve("com/example/domain/Meeting.java"));
    assertThat(actual).contains("void setOrganizer(String organizer)");
    assertThat(actual).contains("void setAttendees(List<String> attendees)");
    assertThat(actual).contains("void setVenue(String venue)");
    // Inherited properties (from BaseEvent) are NOT re-generated in Meeting
    assertThat(actual).doesNotContain("void setTitle");
}
```

- [ ] **Step 3: Run test to verify it fails**

```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest\$ExtendedOntologyTests.mutableInheritedShapeGeneratesSetters"
```
Expected: FAIL — setters not yet generated.

- [ ] **Step 4: Run test after implementation**

The implementation from Task 3 already handles this (setters loop uses `shape.properties()` which only returns the shape's own properties, not inherited ones). Run:

```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest\$ExtendedOntologyTests.mutableInheritedShapeGeneratesSetters"
```
Expected: PASS

- [ ] **Step 5: Update `expected/Meeting.java` to include setters**

Run the full test suite to see the new `Meeting.java` content, then update `expected/Meeting.java` to match. The existing `generatesInterfaceWithInheritance` test validates against this file — it should continue to pass after the update:

```bash
./gradlew :rdf-generator:test --tests "JavaInterfaceGeneratorTest\$ExtendedOntologyTests.generatesInterfaceWithInheritance"
```
Expected: PASS

- [ ] **Step 6: Run full test suite**

```bash
./gradlew :rdf-generator:test
```
Expected: All tests PASS.

- [ ] **Step 7: Commit**

```bash
git add rdf-generator/src/test/resources/extended-ontology.ttl \
        rdf-generator/src/test/resources/expected/Meeting.java \
        rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JavaInterfaceGeneratorTest.java
git commit -m "test(generator): validate setter generation with shape inheritance"
```

---

## Task 6: Full Build Verification

- [ ] **Step 1: Build all modules**

```bash
./gradlew build
```
Expected: BUILD SUCCESSFUL — all modules compile and all tests pass.

- [ ] **Step 2: Run functional tests for the Gradle plugin**

```bash
./gradlew :rdf-generator-gradle:functionalTest
```
Expected: BUILD SUCCESSFUL — Gradle plugin functional tests pass (these test the full pipeline including the generator).

- [ ] **Step 3: If Gradle functional tests use a sample TTL, update it**

Check `rdf-generator-gradle/src/functionalTest/resources/` for any sample ontology TTL files. If any define shapes that now need mutable support, update them as needed. If none exist, skip.

- [ ] **Step 4: Final commit if any gradle plugin test fixtures were updated**

```bash
git add rdf-generator-gradle/
git commit -m "test(gradle-plugin): update functional test fixtures for mutable flag"
```

---

## Self-Review

**Spec coverage:**
- ✅ `hsd:mutable` vocabulary constant — Task 1
- ✅ `HsdShape.isMutable()` — Task 2
- ✅ Setter generation in `JavaInterfaceGenerator` — Task 3
- ✅ Non-mutable shapes unchanged — Task 4
- ✅ Inheritance: setters only for own properties (not inherited) — Task 5
- ✅ Full build — Task 6

**Placeholder scan:**
- Task 3, Step 5 includes a note about JavaPoet formatting — the expected file must match exactly. The step instructs to run the test and adjust; this is correct (not a placeholder — it acknowledges a formatting alignment step).

**Type consistency:**
- `isMutable()` defined in Task 2, used in Task 3 ✅
- `generateSetterMethod(prop, path, shapeIndex)` defined and used in Task 3 ✅
- `setterName` uses `prop.name()` which is `HsdNamed.name()` — same method used for getter names ✅
- Return type for optional setters: `T` (not `Optional<T>`) — consistent with how the existing proxy setter API works ✅