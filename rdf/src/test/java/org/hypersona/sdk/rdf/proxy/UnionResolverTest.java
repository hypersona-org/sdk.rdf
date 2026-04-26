package org.hypersona.sdk.rdf.proxy;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.hypersona.sdk.rdf.ModelTestHelpers.modelBuilderWithId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnionResolverTest {

    private static final DynamicResolver IDENTITY = v -> v;
    private static final IRI RDF_TYPE = SimpleValueFactory.getInstance().createIRI(org.hypersona.sdk.rdf.context.Rdf.TYPE);

    // ── well-formed fixtures ────────────────────────────────────────────
    @Rdf sealed interface Pet permits Dog, Cat {}
    @Rdf @Type("iri:Dog") non-sealed interface Dog extends Pet {}
    @Rdf @Type("iri:Cat") non-sealed interface Cat extends Pet {}

    // ── most-specific via Java subtype relation ─────────────────────────
    @Rdf sealed interface Shape permits AnyShape, Rectangle {}
    @Rdf @Type("iri:Shape") non-sealed interface AnyShape  extends Shape {}
    @Rdf @Type("iri:Rect")  non-sealed interface Rectangle extends Shape, AnyShape {}

    // ── ambiguous (two incomparable permits match) ──────────────────────
    @Rdf sealed interface Ambiguous permits Left, Right {}
    @Rdf @Type("iri:A") non-sealed interface Left  extends Ambiguous {}
    @Rdf @Type("iri:B") non-sealed interface Right extends Ambiguous {}

    // ── malformed: permit missing @Type ─────────────────────────────────
    @Rdf sealed interface MissingType permits GoodPermit, NoTypePermit {}
    @Rdf @Type("iri:Good") non-sealed interface GoodPermit   extends MissingType {}
    @Rdf                   non-sealed interface NoTypePermit extends MissingType {}

    // ── malformed: permit missing @Rdf ──────────────────────────────────
    @Rdf sealed interface MissingRdf permits RdfPermit, NonRdfPermit {}
    @Rdf @Type("iri:X") non-sealed interface RdfPermit    extends MissingRdf {}
    @Type("iri:Y")      non-sealed interface NonRdfPermit extends MissingRdf {}

    // Non-union types for the isUnion predicate
    @Rdf interface NotSealed {}
    sealed interface SealedNotRdf permits SealedNotRdfImpl {}
    non-sealed interface SealedNotRdfImpl extends SealedNotRdf {}

    @Nested
    class IsUnion {

        @Test
        void trueForSealedRdfInterface() {
            assertThat(UnionResolver.isUnion(Pet.class)).isTrue();
        }

        @Test
        void falseForNonSealedRdfInterface() {
            assertThat(UnionResolver.isUnion(NotSealed.class)).isFalse();
        }

        @Test
        void falseForSealedWithoutRdfAnnotation() {
            assertThat(UnionResolver.isUnion(SealedNotRdf.class)).isFalse();
        }

        @Test
        void falseForConcretePermit() {
            assertThat(UnionResolver.isUnion(Dog.class)).isFalse();
        }

        @Test
        void falseForNull() {
            assertThat(UnionResolver.isUnion(null)).isFalse();
        }
    }

    @Nested
    class Resolve {

        @Test
        void picksSinglePermitMatchingRdfType() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject).add(RDF_TYPE, "iri:Dog").build();
            var proxy = new RdfProxy(model, subject);

            assertThat(UnionResolver.resolve(Pet.class, proxy, IDENTITY)).isSameAs(Dog.class);
        }

        @Test
        void picksMostSpecificWhenMultiplePermitsMatchInDiamond() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject)
                    .add(RDF_TYPE, "iri:Shape")
                    .add(RDF_TYPE, "iri:Rect")
                    .build();
            var proxy = new RdfProxy(model, subject);

            assertThat(UnionResolver.resolve(Shape.class, proxy, IDENTITY)).isSameAs(Rectangle.class);
        }

        @Test
        void failsOnMissingRdfType() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject).build();
            var proxy = new RdfProxy(model, subject);

            assertThatThrownBy(() -> UnionResolver.resolve(Pet.class, proxy, IDENTITY))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("no permitted subtype matches");
        }

        @Test
        void failsOnUnknownRdfType() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject).add(RDF_TYPE, "iri:Unknown").build();
            var proxy = new RdfProxy(model, subject);

            assertThatThrownBy(() -> UnionResolver.resolve(Pet.class, proxy, IDENTITY))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("no permitted subtype matches");
        }

        @Test
        void failsOnIrreduciblyAmbiguousTypes() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject)
                    .add(RDF_TYPE, "iri:A")
                    .add(RDF_TYPE, "iri:B")
                    .build();
            var proxy = new RdfProxy(model, subject);

            assertThatThrownBy(() -> UnionResolver.resolve(Ambiguous.class, proxy, IDENTITY))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("multiple unrelated permits");
        }

        @Test
        void failsWhenPermitMissingTypeAnnotation() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject).add(RDF_TYPE, "iri:Good").build();
            var proxy = new RdfProxy(model, subject);

            assertThatThrownBy(() -> UnionResolver.resolve(MissingType.class, proxy, IDENTITY))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("missing @Type");
        }

        @Test
        void failsWhenPermitMissingRdfAnnotation() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject).add(RDF_TYPE, "iri:X").build();
            var proxy = new RdfProxy(model, subject);

            assertThatThrownBy(() -> UnionResolver.resolve(MissingRdf.class, proxy, IDENTITY))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("not annotated with @Rdf");
        }

        @Test
        void honorsDynamicResolverWhenMatchingTypeIris() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject).add(RDF_TYPE, "resolved:Dog").build();
            var proxy = new RdfProxy(model, subject);
            DynamicResolver prefix = v -> v.startsWith("iri:") ? "resolved:" + v.substring(4) : v;

            assertThat(UnionResolver.resolve(Pet.class, proxy, prefix)).isSameAs(Dog.class);
        }
    }

    @Nested
    class TryResolve {

        @Test
        void emptyWhenNoRdfType() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject).build();
            var proxy = new RdfProxy(model, subject);

            assertThat(UnionResolver.tryResolve(Pet.class, proxy, IDENTITY)).isEmpty();
        }

        @Test
        void emptyWhenNoMatch() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject).add(RDF_TYPE, "iri:Other").build();
            var proxy = new RdfProxy(model, subject);

            assertThat(UnionResolver.tryResolve(Pet.class, proxy, IDENTITY)).isEmpty();
        }

        @Test
        void stillThrowsOnAmbiguousMatch() {
            var subject = SimpleValueFactory.getInstance().createBNode();
            var model = modelBuilderWithId(subject)
                    .add(RDF_TYPE, "iri:A")
                    .add(RDF_TYPE, "iri:B")
                    .build();
            var proxy = new RdfProxy(model, subject);

            assertThatThrownBy(() -> UnionResolver.tryResolve(Ambiguous.class, proxy, IDENTITY))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
