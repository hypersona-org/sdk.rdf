package org.hypersona.sdk.rdf.generator.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DomainModelTest {

    @Test
    void shapesByIriIndexesCorrectly() {
        var shape1 = new ShapeDefinition("urn:shape1", "Shape1", null, List.of(), null, List.of());
        var shape2 = new ShapeDefinition("urn:shape2", "Shape2", null, List.of(), null, List.of());
        var model = new DomainModel(List.of(shape1, shape2), List.of());

        var index = model.shapesByIri();

        assertThat(index).hasSize(2);
        assertThat(index.get("urn:shape1")).isSameAs(shape1);
        assertThat(index.get("urn:shape2")).isSameAs(shape2);
    }

    @Test
    void enumerationsByIriIndexesCorrectly() {
        var enum1 = new EnumerationDefinition("urn:enum1", "Enum1",
                List.of(new EnumerationDefinition.Member("urn:m1", "m1")));
        var enum2 = new EnumerationDefinition("urn:enum2", "Enum2", List.of());
        var model = new DomainModel(List.of(), List.of(enum1, enum2));

        var index = model.enumerationsByIri();

        assertThat(index).hasSize(2);
        assertThat(index.get("urn:enum1")).isSameAs(enum1);
        assertThat(index.get("urn:enum2")).isSameAs(enum2);
    }
}
