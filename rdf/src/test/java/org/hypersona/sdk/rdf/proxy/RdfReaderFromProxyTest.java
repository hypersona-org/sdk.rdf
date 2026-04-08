package org.hypersona.sdk.rdf.proxy;

import org.hypersona.sdk.rdf.proxy.annotations.Id;
import org.hypersona.sdk.rdf.proxy.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.proxy.annotations.Predicate;
import org.hypersona.sdk.rdf.proxy.annotations.Rdf;
import org.hypersona.sdk.rdf.proxy.annotations.Type;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RdfProxyFromProxyTest {

	private static final String SUBJECT = "urn:test:subject1";
	private static final String PRED_NAME = "urn:test:name";

	private static final String TYPE_IRI = "urn:test:type:Person";
	private static final String RDF_TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";

	@Rdf
	@JsonLdContext("https://www.w3.org/ns/credentials/v2")
	interface TestPerson extends RdfProxyAware {
		@Id String getId();
		@Predicate(PRED_NAME) String getName();
	}

	@Rdf
	interface MinimalProxy {
		@Id String getId();
	}

	/** Simulates an application interface that re-declares getProxy() without @RdfProxy. */
	@Rdf
	interface RdfProxyAwareSubInterface extends RdfProxyAware {
		@Id String getId();
		@Override RdfProxy getProxy(); // re-declared without @RdfProxy — this is the bug scenario
	}

	@Rdf
	@Type(TYPE_IRI)
	interface TypedProxy {
		@Id String getId();
	}

	private RdfProxy createTestReader() {
		var vf = SimpleValueFactory.getInstance();
		var model = new ModelBuilder()
				.subject(SUBJECT)
				.add(vf.createIRI(PRED_NAME), "Alice")
				.build();
		return new RdfProxy(model, vf.createIRI(SUBJECT));
	}

	@Nested
	class FromProxy {

		@Test
		void extractsReaderFromRdfProxy() {
			var rdfProxy = createTestReader();
			var proxy = rdfProxy.as(TestPerson.class);

			var extracted = RdfProxy.fromProxy(proxy);

			assertThat(extracted).isPresent();
			assertThat(extracted.get().getId()).isEqualTo(SUBJECT);
			assertThat(extracted.get().getModel()).isEqualTo(rdfProxy.getModel());
		}

		@Test
		void returnsEmptyForNonProxy() {
			var result = RdfProxy.fromProxy("not a proxy");

			assertThat(result).isEmpty();
		}

		@Test
		void returnsEmptyForNull() {
			var result = RdfProxy.fromProxy(null);

			assertThat(result).isEmpty();
		}

		@Test
		void extractsReaderWhenGetProxyIsRedeclaredWithoutAnnotation() {
			var rdfProxy = createTestReader();
			var proxy = rdfProxy.as(RdfProxyAwareSubInterface.class);

			// getProxy() is re-declared in RdfProxyAwareSubInterface without @RdfProxy —
			// the handler must walk the interface hierarchy to find the annotation on RdfProxyAware
			var result = proxy.getProxy();

			assertThat(result).isNotNull();
			assertThat(result.getId()).isEqualTo(SUBJECT);
		}

		@Test
		void returnsEmptyForProxyWithForeignInvocationHandler() {
			InvocationHandler foreignHandler = (proxy, method, args) -> null;
			var proxy = Proxy.newProxyInstance(
					RdfProxy.class.getClassLoader(),
					new Class<?>[]{ MinimalProxy.class },
					foreignHandler
			);

			var result = RdfProxy.fromProxy(proxy);

			assertThat(result).isEmpty();
		}
	}

	@Nested
	class ResolveRootSubject {

		private static final SimpleValueFactory VF = SimpleValueFactory.getInstance();

		@Test
		void returnsSubjectMatchingTypeAnnotation() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(RDF_TYPE), VF.createIRI(TYPE_IRI))
					.add(VF.createIRI(PRED_NAME), "Alice")
					.build();

			var subject = RdfProxy.resolveRootSubject(model, TypedProxy.class);

			assertThat(subject).isEqualTo(VF.createIRI(SUBJECT));
		}

		@Test
		void throwsWhenTypeAnnotationPresentButNoMatchingSubject() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(RDF_TYPE), VF.createIRI("urn:test:type:Other"))
					.build();

			assertThatThrownBy(() -> RdfProxy.resolveRootSubject(model, TypedProxy.class))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("No subject found with rdf:type");
		}

		@Test
		void returnsFirstIriSubjectWhenNoTypeAnnotation() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(PRED_NAME), "Alice")
					.build();

			var subject = RdfProxy.resolveRootSubject(model, MinimalProxy.class);

			assertThat(subject).isEqualTo(VF.createIRI(SUBJECT));
		}

		@Test
		void returnsBlankNodeWhenOnlyBlankNodeSubjects() {
			var bnode = VF.createBNode("b0");
			var model = new ModelBuilder()
					.subject(bnode)
					.add(VF.createIRI(PRED_NAME), "Alice")
					.build();

			var subject = RdfProxy.resolveRootSubject(model, MinimalProxy.class);

			assertThat(subject).isEqualTo(bnode);
		}

		@Test
		void throwsWhenModelIsEmptyAndNoTypeAnnotation() {
			var model = new ModelBuilder().build();

			assertThatThrownBy(() -> RdfProxy.resolveRootSubject(model, MinimalProxy.class))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("No subject found in model");
		}
	}

	@Nested
	class JsonLdContextAnnotation {

		@Test
		void isRetainedAtRuntime() {
			var annotation = TestPerson.class.getAnnotation(JsonLdContext.class);

			assertThat(annotation).isNotNull();
			assertThat(annotation.value()).containsExactly("https://www.w3.org/ns/credentials/v2");
		}

		@Test
		void supportsMultipleContexts() {
			@Rdf
			@JsonLdContext({"https://ctx1.example.org", "https://ctx2.example.org"})
			interface MultiContext {
				@Id String getId();
			}

			var annotation = MultiContext.class.getAnnotation(JsonLdContext.class);

			assertThat(annotation).isNotNull();
			assertThat(annotation.value()).containsExactly(
					"https://ctx1.example.org",
					"https://ctx2.example.org"
			);
		}

		@Test
		void isAbsentWhenNotAnnotated() {
			var annotation = MinimalProxy.class.getAnnotation(JsonLdContext.class);

			assertThat(annotation).isNull();
		}
	}
}
