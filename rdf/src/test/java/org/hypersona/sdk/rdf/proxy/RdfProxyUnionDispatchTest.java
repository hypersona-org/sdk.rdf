package org.hypersona.sdk.rdf.proxy;

import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RdfProxyUnionDispatchTest {

    private static final String DOC_TYPE  = "urn:ex:Document";
    private static final String IMG_TYPE  = "urn:ex:Image";

    private static final String P_ITEMS   = "urn:ex:items";
    private static final String P_PRIMARY = "urn:ex:primary";
    private static final String P_TITLE   = "urn:ex:title";
    private static final String P_CAPTION = "urn:ex:caption";

    // ── Union definition ──────────────────────────────────────────────
    @Rdf
    sealed interface Item permits Document, Image {}

    @Rdf @Type(DOC_TYPE) non-sealed interface Document extends Item {
        @Id String getId();
        @Predicate(P_TITLE) String getTitle();
        @Predicate(P_TITLE) void setTitle(String title);
    }

    @Rdf @Type(IMG_TYPE) non-sealed interface Image extends Item {
        @Id String getId();
        @Predicate(P_CAPTION) String getCaption();
        @Predicate(P_CAPTION) void setCaption(String caption);
    }

    // ── Container using the union at property level ──────────────────
    @Rdf
    interface Collection {
        @Id String getId();
        @Predicate(P_ITEMS) List<Item> getItems();
        @Predicate(P_ITEMS) void setItems(List<Item> items);
        @Predicate(P_PRIMARY) Item getPrimary();
        @Predicate(P_PRIMARY) void setPrimary(Item primary);
        @Predicate(P_PRIMARY) Optional<Item> getPrimaryOpt();
    }

    // Unrelated type for the setter guard test
    @Rdf interface Other {
        @Id String getId();
    }

    private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

    private static org.eclipse.rdf4j.model.Model collectionModel() {
        var model = new LinkedHashModel();
        var col = VF.createIRI("urn:ex:col");
        var a   = VF.createIRI("urn:ex:a");
        var b   = VF.createIRI("urn:ex:b");
        var c   = VF.createIRI("urn:ex:c");
        var rdfType = VF.createIRI(org.hypersona.sdk.rdf.context.Rdf.TYPE);

        model.add(col, VF.createIRI(P_ITEMS),   a);
        model.add(col, VF.createIRI(P_ITEMS),   b);
        model.add(col, VF.createIRI(P_PRIMARY), c);

        model.add(a, rdfType, VF.createIRI(DOC_TYPE));
        model.add(a, VF.createIRI(P_TITLE), VF.createLiteral("First"));

        model.add(b, rdfType, VF.createIRI(IMG_TYPE));
        model.add(b, VF.createIRI(P_CAPTION), VF.createLiteral("Second"));

        model.add(c, rdfType, VF.createIRI(DOC_TYPE));
        model.add(c, VF.createIRI(P_TITLE), VF.createLiteral("Primary"));

        return model;
    }

    @Nested
    class ReadSide {

        @Test
        void listOfUnionDispatchesEachElementToConcretePermit() {
            var proxy = new RdfProxy(collectionModel(), VF.createIRI("urn:ex:col"));
            var collection = proxy.as(Collection.class);

            var items = collection.getItems();

            assertThat(items).hasSize(2);
            assertThat(items.get(0)).isInstanceOf(Document.class);
            assertThat(items.get(1)).isInstanceOf(Image.class);
            assertThat(((Document) items.get(0)).getTitle()).isEqualTo("First");
            assertThat(((Image) items.get(1)).getCaption()).isEqualTo("Second");
        }

        @Test
        void singleValuedUnionDispatchesToConcretePermit() {
            var proxy = new RdfProxy(collectionModel(), VF.createIRI("urn:ex:col"));
            var collection = proxy.as(Collection.class);

            var primary = collection.getPrimary();

            assertThat(primary).isInstanceOf(Document.class);
            assertThat(((Document) primary).getTitle()).isEqualTo("Primary");
        }

        @Test
        void optionalUnionResolvesWhenTypePresent() {
            var proxy = new RdfProxy(collectionModel(), VF.createIRI("urn:ex:col"));
            var collection = proxy.as(Collection.class);

            var primary = collection.getPrimaryOpt();

            assertThat(primary).isPresent();
            assertThat(primary.get()).isInstanceOf(Document.class);
        }

        @Test
        void optionalUnionEmptyWhenMemberHasNoMatchingType() {
            var model = new LinkedHashModel();
            var col = VF.createIRI("urn:ex:col");
            var p   = VF.createIRI("urn:ex:p");
            model.add(col, VF.createIRI(P_PRIMARY), p);
            model.add(p, VF.createIRI(org.hypersona.sdk.rdf.context.Rdf.TYPE), VF.createIRI("urn:ex:Unknown"));

            var proxy = new RdfProxy(model, col);
            var collection = proxy.as(Collection.class);

            assertThat(collection.getPrimaryOpt()).isEmpty();
        }

        @Test
        void directAsOnUnionResolvesToConcretePermit() {
            var model = new LinkedHashModel();
            var s = VF.createIRI("urn:ex:s");
            model.add(s, VF.createIRI(org.hypersona.sdk.rdf.context.Rdf.TYPE), VF.createIRI(IMG_TYPE));
            model.add(s, VF.createIRI(P_CAPTION), VF.createLiteral("hi"));

            var item = new RdfProxy(model, s).as(Item.class);

            assertThat(item).isInstanceOf(Image.class);
            assertThat(((Image) item).getCaption()).isEqualTo("hi");
        }

        @Test
        void directAsOnUnionThrowsWhenNoTypeMatches() {
            var model = new LinkedHashModel();
            var s = VF.createIRI("urn:ex:s");
            model.add(s, VF.createIRI(org.hypersona.sdk.rdf.context.Rdf.TYPE), VF.createIRI("urn:ex:Unknown"));

            var rdfProxy = new RdfProxy(model, s);

            assertThatThrownBy(() -> rdfProxy.as(Item.class))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("no permitted subtype matches");
        }
    }

    @Nested
    class WriteSide {

        @Test
        void setPrimaryWithPermittedSubtypeSucceeds() {
            var collection = RdfProxy.create(Collection.class, "urn:ex:col");
            var doc = RdfProxy.create(Document.class, "urn:ex:d");
            doc.setTitle("T");

            collection.setPrimary(doc);

            // Re-read through the union to prove the triples are coherent
            var backing = RdfProxy.fromProxy(collection).orElseThrow();
            var roundTrip = backing.as(Collection.class).getPrimary();
            assertThat(roundTrip).isInstanceOf(Document.class);
            assertThat(((Document) roundTrip).getTitle()).isEqualTo("T");
        }

        @Test
        void setItemsWithPermittedSubtypesSucceeds() {
            var collection = RdfProxy.create(Collection.class, "urn:ex:col");
            var doc = RdfProxy.create(Document.class, "urn:ex:d");
            doc.setTitle("T");
            var img = RdfProxy.create(Image.class, "urn:ex:i");
            img.setCaption("C");

            collection.setItems(List.of(doc, img));

            var backing = RdfProxy.fromProxy(collection).orElseThrow();
            var items = backing.as(Collection.class).getItems();
            assertThat(items).hasSize(2);
            assertThat(items)
                    .extracting(Object::getClass)
                    .anyMatch(Document.class::isAssignableFrom)
                    .anyMatch(Image.class::isAssignableFrom);
        }

        @Test
        void setItemsWithNonPermittedSubtypeThrows() {
            var collection = RdfProxy.create(Collection.class, "urn:ex:col");
            var other = RdfProxy.create(Other.class, "urn:ex:o");

            @SuppressWarnings({"unchecked", "rawtypes"})
            List<Item> items = (List) List.of(other);

            assertThatThrownBy(() -> collection.setItems(items))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("not a permitted subtype");
        }
    }
}
