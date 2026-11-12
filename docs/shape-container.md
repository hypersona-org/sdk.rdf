# Create the container with the shape

`ShapeContainer.create` builds two resources. The shape resource has the interface's `rdf:type`. The container resource is `https://www.w3.org/ns/lws#Container` and has a `dcterms:title`. The container does not declare `dcterms:conformsTo`. A container URL is not a grant. The server still decides whether the caller may create the shape.

```java
ShapeContainer.Created created = ShapeContainer.create(
        TodoShape.class,
        "https://example.org/todo/1",
        "https://example.org/store/todos",
        "Todos");
```

`TodoShape` is an `@Rdf` interface with `@Type` set to the shape's class IRI.

These calls throw `IllegalArgumentException` and create nothing:

- The type is missing, or it is an `https://www.w3.org/ns/lws#` type. Create on `lws#Container` does not create a container.
- The class has no `@Rdf`.
- The title is blank.
- The shape IRI and the container IRI are the same, or either one is not an absolute IRI.

`ShapeContainerTest` states those refusals. This page did not send a storage request.
