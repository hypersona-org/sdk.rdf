package org.hypersona.sdk.rdf.quarkus;

import jakarta.enterprise.inject.Instance;
import jakarta.ws.rs.core.MultivaluedHashMap;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.annotation.Annotation;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RdfUnionRoundTripTest {

    // Mirrors what the generator would emit for an ontology with hsd:oneOf.
    @Rdf
    sealed interface CollectionItemsValue permits Document, Image {}

    @Rdf @Type("urn:test:Document")
    non-sealed interface Document extends CollectionItemsValue {
        @Id String getId();
        @Predicate("urn:test:title") String getTitle();
        @Predicate("urn:test:title") void setTitle(String title);
    }

    @Rdf @Type("urn:test:Image")
    non-sealed interface Image extends CollectionItemsValue {
        @Id String getId();
        @Predicate("urn:test:caption") String getCaption();
        @Predicate("urn:test:caption") void setCaption(String caption);
    }

    @Rdf @Type("urn:test:Collection")
    interface Collection {
        @Id String getId();
        @Predicate("urn:test:items") List<CollectionItemsValue> getItems();
        @Predicate("urn:test:items") void setItems(List<CollectionItemsValue> items);
    }

    private final RdfBodyHandler bodyHandler = new RdfBodyHandler(
            new JsonLdToRdfConverter(null),
            new RdfToJsonLdConverter(null)
    );

    private static RdfQuarkusConfig defaultConfig() {
        var config = mock(RdfQuarkusConfig.class);
        when(config.jsonLdAliases()).thenReturn(Optional.empty());
        return config;
    }

    @SuppressWarnings("unchecked")
    private static Instance<JsonLdContextResolver> noResolverInstance() {
        Instance<JsonLdContextResolver> noResolver = mock(Instance.class);
        when(noResolver.isUnsatisfied()).thenReturn(true);
        return noResolver;
    }

    private final RdfMessageBodyReader reader = new RdfMessageBodyReader(bodyHandler, defaultConfig());
    private final RdfMessageBodyWriter writer = new RdfMessageBodyWriter(bodyHandler, noResolverInstance(), defaultConfig());

    private Collection buildCollection() {
        var doc = RdfProxy.create(Document.class, "urn:test:d1");
        doc.setTitle("First");
        var img = RdfProxy.create(Image.class, "urn:test:i1");
        img.setCaption("Second");

        var collection = RdfProxy.create(Collection.class, "urn:test:col1");
        collection.setItems(List.of(doc, img));
        return collection;
    }

    @Test
    void turtleRoundTripDispatchesUnionMembers() throws Exception {
        var collection = buildCollection();
        var output = new ByteArrayOutputStream();

        writer.writeTo(collection, Collection.class, Collection.class,
                new Annotation[0], RdfMediaTypes.TEXT_TURTLE_TYPE,
                new MultivaluedHashMap<>(), output);

        @SuppressWarnings({"unchecked", "rawtypes"})
        Object result = reader.readFrom(
                (Class) Collection.class, Collection.class, new Annotation[0],
                RdfMediaTypes.TEXT_TURTLE_TYPE, new MultivaluedHashMap<>(),
                new ByteArrayInputStream(output.toByteArray()));

        assertThat(result).isInstanceOf(Collection.class);
        var roundTrip = (Collection) result;
        var items = roundTrip.getItems();

        assertThat(items).hasSize(2);
        assertThat(items).anyMatch(Document.class::isInstance);
        assertThat(items).anyMatch(Image.class::isInstance);

        var doc = items.stream().filter(Document.class::isInstance)
                .map(Document.class::cast).findFirst().orElseThrow();
        var img = items.stream().filter(Image.class::isInstance)
                .map(Image.class::cast).findFirst().orElseThrow();

        assertThat(doc.getTitle()).isEqualTo("First");
        assertThat(img.getCaption()).isEqualTo("Second");
    }

    @Test
    void jsonLdRoundTripDispatchesUnionMembers() throws Exception {
        var collection = buildCollection();
        var output = new ByteArrayOutputStream();

        writer.writeTo(collection, Collection.class, Collection.class,
                new Annotation[0], RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
                new MultivaluedHashMap<>(), output);

        @SuppressWarnings({"unchecked", "rawtypes"})
        Object result = reader.readFrom(
                (Class) Collection.class, Collection.class, new Annotation[0],
                RdfMediaTypes.APPLICATION_LD_JSON_TYPE, new MultivaluedHashMap<>(),
                new ByteArrayInputStream(output.toByteArray()));

        assertThat(result).isInstanceOf(Collection.class);
        var items = ((Collection) result).getItems();
        assertThat(items).hasSize(2);
        assertThat(items).anyMatch(Document.class::isInstance);
        assertThat(items).anyMatch(Image.class::isInstance);

        var doc = items.stream().filter(Document.class::isInstance)
                .map(Document.class::cast).findFirst().orElseThrow();
        var img = items.stream().filter(Image.class::isInstance)
                .map(Image.class::cast).findFirst().orElseThrow();

        assertThat(doc.getTitle()).isEqualTo("First");
        assertThat(img.getCaption()).isEqualTo("Second");
    }
}
