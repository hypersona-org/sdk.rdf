package org.hypersona.sdk.rdf.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.util.Models;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.repository.sail.SailRepository;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.eclipse.rdf4j.sail.memory.MemoryStore;
import org.eclipse.rdf4j.sail.shacl.ShaclValidator;
import org.hypersona.sdk.rdf.generator.ontology.ParsedOntology;
import org.hypersona.sdk.rdf.generator.validation.ShapeValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * THU-896: the SHACL that {@link ShaclGenerator} writes says what {@link ShapeValidator} checks, so any RDF tool can
 * validate data against a Hypersona shape. One test pins the mapping, one runs RDF4J's SHACL engine and
 * {@code ShapeValidator} on the same data and expects the same verdict.
 */
class ShaclGeneratorTest {

    private static final String PREFIXES = """
            @prefix schema: <https://schema.org/> .
            @prefix todo:   <https://shapehub.hypersona.org/todo/1.0.0#> .
            @prefix ex:     <https://example.org/ontology#> .
            @prefix edge:   <https://example.org/edge#> .
            @prefix dt:     <https://example.org/datatypes#> .
            @prefix xsd:    <http://www.w3.org/2001/XMLSchema#> .
            """;

    private static final String GOOD_TODO = """
            <urn:todo:1> a schema:Action ;
                schema:name "Buy milk" ;
                schema:endTime "2026-11-05T10:00:00Z"^^xsd:dateTime ;
                schema:actionStatus todo:status_open ;
                schema:agent <https://example.com/people/ada> ;
                schema:result <urn:checklist:1> .
            <urn:checklist:1> a todo:Checklist ;
                schema:name "Groceries" ;
                schema:itemListElement "milk", "eggs" .
            """;

    private static final String DATATYPES = """
            @prefix hsd:  <https://hypersona.org/sdk/domain#> .
            @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
            @prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
            @prefix dt:   <https://example.org/datatypes#> .

            dt:ValuesShape a hsd:Shape ; rdfs:label "Values" ; hsd:targetClass dt:Values ;
                hsd:property dt:int, dt:integer, dt:boolean, dt:double, dt:decimal, dt:count, dt:text .
            dt:int a hsd:Property ; rdfs:label "int" ; hsd:path dt:int ; hsd:datatype xsd:int ; hsd:maxCount 1 .
            dt:integer a hsd:Property ; rdfs:label "integer" ; hsd:path dt:integer ; hsd:datatype xsd:integer ;
                hsd:maxCount 1 .
            dt:boolean a hsd:Property ; rdfs:label "boolean" ; hsd:path dt:boolean ; hsd:datatype xsd:boolean ;
                hsd:maxCount 1 .
            dt:double a hsd:Property ; rdfs:label "double" ; hsd:path dt:double ; hsd:datatype xsd:double ;
                hsd:maxCount 1 .
            dt:decimal a hsd:Property ; rdfs:label "decimal" ; hsd:path dt:decimal ; hsd:datatype xsd:decimal ;
                hsd:maxCount 1 .
            dt:count a hsd:Property ; rdfs:label "count" ; hsd:path dt:count ;
                hsd:datatype xsd:nonNegativeInteger ; hsd:maxCount 1 .
            dt:text a hsd:Property ; rdfs:label "text" ; hsd:path dt:text ; hsd:datatype xsd:string ;
                hsd:maxCount 1 .
            """;

    private final ShaclGenerator generator = new ShaclGenerator();

    static Stream<Arguments> cases() {
        return Stream.of(
                // The to-do package: counts, datatypes, an enumeration, a link, a nested shape, inheritance.
                Arguments.of("/todo-ontology.ttl", "good to-do", GOOD_TODO, "urn:todo:1", true),
                Arguments.of("/todo-ontology.ttl", "missing name",
                        GOOD_TODO.replace("schema:name \"Buy milk\" ;", ""), "urn:todo:1", false),
                Arguments.of("/todo-ontology.ttl", "two names",
                        GOOD_TODO.replace("\"Buy milk\"", "\"Buy milk\", \"Buy oat milk\""), "urn:todo:1", false),
                Arguments.of("/todo-ontology.ttl", "plain string for a date",
                        GOOD_TODO.replace("^^xsd:dateTime", ""), "urn:todo:1", false),
                Arguments.of("/todo-ontology.ttl", "ill-formed date",
                        GOOD_TODO.replace("\"2026-11-05T10:00:00Z\"", "\"tomorrow\""), "urn:todo:1", false),
                Arguments.of("/todo-ontology.ttl", "date with -00:00",
                        GOOD_TODO.replace("10:00:00Z", "10:00:00-00:00"), "urn:todo:1", false),
                Arguments.of("/todo-ontology.ttl", "not a member",
                        GOOD_TODO.replace("todo:status_open", "todo:status_bogus"), "urn:todo:1", false),
                Arguments.of("/todo-ontology.ttl", "literal for a link",
                        GOOD_TODO.replace("<https://example.com/people/ada>", "\"ada\""), "urn:todo:1", false),
                Arguments.of("/todo-ontology.ttl", "nested node without its title",
                        GOOD_TODO.replace("schema:name \"Groceries\" ;", ""), "urn:todo:1", false),
                Arguments.of("/todo-ontology.ttl", "inherited property missing", """
                        <urn:todo:2> a todo:UrgentTodo ;
                            todo:reminderAt "2026-11-04T09:00:00Z"^^xsd:dateTime .
                        """, "urn:todo:2", false),
                // hsd:oneOf.
                Arguments.of("/union-ontology.ttl", "either permitted shape", """
                        <urn:collection:1> a ex:Collection ; ex:items <urn:c:1>, <urn:d:1> .
                        <urn:c:1> a ex:Container ; ex:label "inbox" .
                        <urn:d:1> a ex:DataResource ; ex:size 42 .
                        """, "urn:collection:1", true),
                Arguments.of("/union-ontology.ttl", "another type", """
                        <urn:collection:1> a ex:Collection ; ex:items <urn:o:1> .
                        <urn:o:1> a ex:Other .
                        """, "urn:collection:1", false),
                Arguments.of("/union-ontology.ttl", "permitted member without its label", """
                        <urn:collection:1> a ex:Collection ; ex:items <urn:c:1> .
                        <urn:c:1> a ex:Container .
                        """, "urn:collection:1", false),
                Arguments.of("/union-ontology.ttl", "xsd:int for xsd:integer", """
                        <urn:collection:1> a ex:Collection ; ex:items <urn:d:1> .
                        <urn:d:1> a ex:DataResource ; ex:size "5"^^xsd:int .
                        """, "urn:collection:1", true),
                // Edge cases: too few values, wrong value kinds, an extends cycle.
                Arguments.of("/edge-ontology.ttl", "wrong kinds", """
                        <urn:e:1> a edge:Edge ; edge:tag "one" ; edge:status "on" ; edge:child "a literal" ;
                            edge:member "a literal" ; edge:count <urn:not:a:literal> ;
                            edge:note "anything", <urn:anything> .
                        """, "urn:e:1", false),
                Arguments.of("/edge-ontology.ttl", "extends cycle", "<urn:l:1> a edge:LoopA .", "urn:l:1", false),
                // Datatype rows: accepted datatypes, bounds, patterns.
                Arguments.of(DATATYPES, "good values", """
                        <urn:v:1> a dt:Values ; dt:int "5"^^xsd:int ; dt:integer "7"^^xsd:long ; dt:boolean true ;
                            dt:double 3 ; dt:decimal "1.50"^^xsd:decimal ;
                            dt:count "3"^^xsd:nonNegativeInteger ; dt:text "hi" .
                        """, "urn:v:1", true),
                Arguments.of(DATATYPES, "int out of range", """
                        <urn:v:1> a dt:Values ; dt:int "9000000000"^^xsd:integer .
                        """, "urn:v:1", false),
                Arguments.of(DATATYPES, "integer past 64 bits", """
                        <urn:v:1> a dt:Values ; dt:integer "99999999999999999999"^^xsd:integer .
                        """, "urn:v:1", false),
                Arguments.of(DATATYPES, "boolean as 1", """
                        <urn:v:1> a dt:Values ; dt:boolean "1"^^xsd:boolean .
                        """, "urn:v:1", false),
                Arguments.of(DATATYPES, "infinite double", """
                        <urn:v:1> a dt:Values ; dt:double "INF"^^xsd:double .
                        """, "urn:v:1", false),
                Arguments.of(DATATYPES, "string for a double", """
                        <urn:v:1> a dt:Values ; dt:double "3" .
                        """, "urn:v:1", false),
                Arguments.of(DATATYPES, "negative count", """
                        <urn:v:1> a dt:Values ; dt:count "-1"^^xsd:nonNegativeInteger .
                        """, "urn:v:1", false),
                Arguments.of(DATATYPES, "integer for a string", """
                        <urn:v:1> a dt:Values ; dt:text 3 .
                        """, "urn:v:1", false));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("cases")
    void shaclAndShapeValidatorAgree(String ontologySource, String name, String data, String focus, boolean valid) {
        var ontology = ontology(ontologySource);
        var dataModel = turtle(PREFIXES + data);

        assertThat(ShapeValidator.of(ontology).validate(dataModel, Values.iri(focus)).isValid())
                .as("ShapeValidator").isEqualTo(valid);
        assertThat(shaclConforms(generator.shapes(ontology), dataModel)).as("SHACL").isEqualTo(valid);
    }

    @Test
    void eachHsdTermHasItsShaclForm() {
        var ontology = ontology("""
                @prefix hsd:    <https://hypersona.org/sdk/domain#> .
                @prefix rdfs:   <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix xsd:    <http://www.w3.org/2001/XMLSchema#> .
                @prefix ex:     <https://example.org/ontology#> .

                ex:Colour a hsd:Enumeration ; rdfs:label "Colour" ; hsd:member ex:red .
                ex:PartShape a hsd:Shape ; rdfs:label "Part" ; hsd:targetClass ex:Part ;
                    hsd:property ex:Part-label .
                ex:Part-label a hsd:Property ; rdfs:label "label" ; hsd:path ex:label ; hsd:datatype xsd:string ;
                    hsd:minCount 1 ; hsd:maxCount 1 .
                ex:ThingShape a hsd:Shape ; rdfs:label "Thing" ; hsd:targetClass ex:Thing ; hsd:extends ex:PartShape ;
                    hsd:property ex:Thing-colour, ex:Thing-part, ex:Thing-either, ex:Thing-link, ex:Thing-any .
                ex:Thing-colour a hsd:Property ; rdfs:label "colour" ; hsd:path ex:colour ; hsd:enumeration ex:Colour .
                ex:Thing-part a hsd:Property ; rdfs:label "part" ; hsd:path ex:part ; hsd:nodeShape ex:PartShape ;
                    hsd:maxCount -1 .
                ex:Thing-either a hsd:Property ; rdfs:label "either" ; hsd:path ex:either ;
                    hsd:oneOf ex:PartShape .
                ex:Thing-link a hsd:Property ; rdfs:label "link" ; hsd:path ex:link ; hsd:uri true ;
                    hsd:class ex:Person .
                ex:Thing-any a hsd:Property ; rdfs:label "any" ; hsd:path ex:any ; hsd:anyValue true .
                """);

        var thing = generator.shapesByShape(ontology).get(Values.iri("https://example.org/ontology#ThingShape"));

        assertThat(Models.isomorphic(thing, turtle("""
                @prefix sh:   <http://www.w3.org/ns/shacl#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
                @prefix ex:   <https://example.org/ontology#> .

                ex:ThingShape a sh:NodeShape ; rdfs:label "Thing" ; sh:targetClass ex:Thing ;
                    sh:property
                        [ sh:path ex:label ; sh:name "label" ; sh:minCount 1 ; sh:maxCount 1 ;
                          sh:datatype xsd:string ],
                        [ sh:path ex:colour ; sh:name "colour" ; sh:in ( ex:red ) ],
                        [ sh:path ex:part ; sh:name "part" ; sh:nodeKind sh:BlankNodeOrIRI ; sh:node ex:PartShape ],
                        [ sh:path ex:either ; sh:name "either" ; sh:nodeKind sh:BlankNodeOrIRI ;
                          sh:or ( [ sh:class ex:Part ; sh:node ex:PartShape ] ) ],
                        [ sh:path ex:link ; sh:name "link" ; sh:nodeKind sh:IRI ],
                        [ sh:path ex:any ; sh:name "any" ] .
                ex:PartShape a sh:NodeShape ; rdfs:label "Part" ; sh:targetClass ex:Part ;
                    sh:property [ sh:path ex:label ; sh:name "label" ; sh:minCount 1 ; sh:maxCount 1 ;
                                  sh:datatype xsd:string ] .
                """))).as(ShaclGenerator.turtle(thing)).isTrue();
    }

    @Test
    void anEmptyEnumerationOrAUnionOfUntypedShapesTakesNoValue() {
        var ontology = ontology("""
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex:   <https://example.org/ontology#> .

                ex:Nothing a hsd:Enumeration ; rdfs:label "Nothing" .
                ex:NoteShape a hsd:Shape ; rdfs:label "Note" .
                ex:BoxShape a hsd:Shape ; rdfs:label "Box" ; hsd:targetClass ex:Box ;
                    hsd:property ex:Box-none, ex:Box-untyped, ex:Box-lost, ex:Box-gone, ex:Box-missing .
                ex:Box-none a hsd:Property ; rdfs:label "none" ; hsd:path ex:none ; hsd:enumeration ex:Nothing ;
                    hsd:maxCount 3 .
                ex:Box-untyped a hsd:Property ; rdfs:label "untyped" ; hsd:path ex:untyped ;
                    hsd:oneOf ex:NoteShape .
                ex:Box-lost a hsd:Property ; rdfs:label "lost" ; hsd:path ex:lost ; hsd:oneOf ex:Unknown .
                ex:Box-gone a hsd:Property ; rdfs:label "gone" ; hsd:path ex:gone ; hsd:enumeration ex:Unknown .
                ex:Box-missing a hsd:Property ; rdfs:label "missing" ; hsd:path ex:missing ;
                    hsd:nodeShape ex:Unknown .
                """);
        var shapes = generator.shapes(ontology);
        var validator = ShapeValidator.of(ontology);
        var box = Values.iri("urn:box:1");

        var noValues = turtle(PREFIXES + "<urn:box:1> a ex:Box .");
        var linksWhereAShapeIsUnknown = turtle(PREFIXES
                + "<urn:box:1> a ex:Box ; ex:lost <urn:x> ; ex:gone <urn:y> ; ex:missing <urn:z> .");
        var aValueOfAnEmptyEnumeration = turtle(PREFIXES + "<urn:box:1> a ex:Box ; ex:none <urn:x> .");
        var aNodeForAnUntypedUnion = turtle(PREFIXES + "<urn:box:1> a ex:Box ; ex:untyped <urn:x> .");

        assertThat(validator.validate(noValues, box).isValid()).isTrue();
        assertThat(shaclConforms(shapes, noValues)).isTrue();
        assertThat(validator.validate(linksWhereAShapeIsUnknown, box).isValid()).isTrue();
        assertThat(shaclConforms(shapes, linksWhereAShapeIsUnknown)).isTrue();
        assertThat(validator.validate(aValueOfAnEmptyEnumeration, box).isValid()).isFalse();
        assertThat(shaclConforms(shapes, aValueOfAnEmptyEnumeration)).isFalse();
        assertThat(validator.validate(aNodeForAnUntypedUnion, box).isValid()).isFalse();
        assertThat(shaclConforms(shapes, aNodeForAnUntypedUnion)).isFalse();
    }

    @Test
    void generateWritesOneFilePerShapeAndOneWithAll(@TempDir Path dir) throws IOException {
        var ontology = ontology("/union-ontology.ttl");

        var written = generator.generate(ontology, dir);

        assertThat(written).extracting(path -> path.getFileName().toString()).containsExactlyInAnyOrder(
                "Collection.shacl.ttl", "Container.shacl.ttl", "DataResource.shacl.ttl", "shapes.shacl.ttl");
        var collection = turtle(Files.readString(dir.resolve("Collection.shacl.ttl")));
        assertThat(Models.isomorphic(collection, generator.shapesByShape(ontology)
                .get(Values.iri("https://example.org/ontology#CollectionShape")))).isTrue();
        assertThat(collection.subjects()).contains(
                Values.iri("https://example.org/ontology#ContainerShape"),
                Values.iri("https://example.org/ontology#DataResourceShape"));
        assertThat(Models.isomorphic(turtle(Files.readString(dir.resolve("shapes.shacl.ttl"))),
                generator.shapes(ontology))).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @org.junit.jupiter.params.provider.ValueSource(strings = {"../escape", "a/b", "shapes", "Shapes", "SHAPES"})
    void generateRefusesAShapeNameThatIsNoPlainFileNameAndWritesNothing(String badName, @TempDir Path dir) {
        var ontology = ontology("""
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex:   <https://example.org/ontology#> .
                ex:AShape a hsd:Shape ; rdfs:label "Fine" ; hsd:targetClass ex:A .
                ex:BShape a hsd:Shape ; rdfs:label "%s" ; hsd:targetClass ex:B .
                """.formatted(badName));
        var out = dir.resolve("out");

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> generator.generate(ontology, out))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(badName);
        assertThat(out).doesNotExist();
        assertThat(dir.resolve("escape.shacl.ttl")).doesNotExist();
    }

    @Test
    void generateRefusesTwoShapesThatWouldWriteTheSameFile(@TempDir Path dir) {
        var ontology = ontology("""
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex:   <https://example.org/ontology#> .
                ex:AShape a hsd:Shape ; rdfs:label "Twin" ; hsd:targetClass ex:A .
                ex:BShape a hsd:Shape ; rdfs:label "Twin" ; hsd:targetClass ex:B .
                """);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> generator.generate(ontology, dir))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Twin.shacl.ttl");
        assertThat(dir).isEmptyDirectory();
    }

    @Test
    void generateRefusesTwoShapeNamesThatDifferOnlyInCase(@TempDir Path dir) {
        var ontology = ontology("""
                @prefix hsd:  <https://hypersona.org/sdk/domain#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix ex:   <https://example.org/ontology#> .
                ex:AShape a hsd:Shape ; rdfs:label "Note" ; hsd:targetClass ex:A .
                ex:BShape a hsd:Shape ; rdfs:label "note" ; hsd:targetClass ex:B .
                """);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> generator.generate(ontology, dir))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("note.shacl.ttl")
                .hasMessageContaining("ignoring case");
        assertThat(dir).isEmptyDirectory();
    }

    private static boolean shaclConforms(Model shapes, Model data) {
        var shapesSail = new MemoryStore();
        var dataSail = new MemoryStore();
        load(shapesSail, shapes);
        load(dataSail, data);
        try {
            var validator = (ShaclValidator.BuilderWithShapes) ShaclValidator.builder().withShapes(shapesSail)
                    .setRdfsSubClassReasoning(false);
            return validator.build().validate(dataSail).conforms();
        } finally {
            shapesSail.shutDown();
            dataSail.shutDown();
        }
    }

    private static void load(MemoryStore sail, Model model) {
        var repository = new SailRepository(sail);
        try (var connection = repository.getConnection()) {
            connection.add(model);
        }
    }

    private static ParsedOntology ontology(String source) {
        try {
            if (source.startsWith("/")) {
                try (InputStream in = ShaclGeneratorTest.class.getResourceAsStream(source)) {
                    return new OntologyParser().parse(in, RDFFormat.TURTLE, "https://example.org/");
                }
            }
            return new OntologyParser().parse(
                    new java.io.ByteArrayInputStream(source.getBytes(StandardCharsets.UTF_8)), RDFFormat.TURTLE,
                    "https://example.org/");
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static Model turtle(String body) {
        try {
            return Rio.parse(new StringReader(body), "", RDFFormat.TURTLE);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
