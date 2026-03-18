package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.hypersona.sdk.rdf.reader.annotations.Type;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RdfReaderFromProxyTest {

	private static final String SUBJECT = "urn:test:subject1";
	private static final String PRED_NAME = "urn:test:name";

	private static final String TYPE_IRI = "urn:test:type:Person";
	private static final String RDF_TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";

	@Rdf
	@JsonLdContext("https://www.w3.org/2018/credentials/v1")
	interface TestPerson extends RdfReaderAware {
		@Id String getId();
		@Predicate(PRED_NAME) String getName();
		@org.hypersona.sdk.rdf.reader.annotations.Reader RdfReader getReader();
	}

	@Rdf
	interface MinimalProxy {
		@Id String getId();
	}

	@Rdf
	@Type(TYPE_IRI)
	interface TypedProxy {
		@Id String getId();
	}

	private RdfReader createTestReader() {
		var vf = SimpleValueFactory.getInstance();
		var model = new ModelBuilder()
				.subject(SUBJECT)
				.add(vf.createIRI(PRED_NAME), "Alice")
				.build();
		return new RdfReader(model, vf.createIRI(SUBJECT));
	}

	@Nested
	class FromProxy {

		@Test
		void extractsReaderFromRdfProxy() {
			var reader = createTestReader();
			var proxy = reader.as(TestPerson.class);

			var extracted = RdfReader.fromProxy(proxy);

			assertThat(extracted).isPresent();
			assertThat(extracted.get().getId()).isEqualTo(SUBJECT);
			assertThat(extracted.get().getModel()).isEqualTo(reader.getModel());
		}

		@Test
		void returnsEmptyForNonProxy() {
			var result = RdfReader.fromProxy("not a proxy");

			assertThat(result).isEmpty();
		}

		@Test
		void returnsEmptyForNull() {
			var result = RdfReader.fromProxy(null);

			assertThat(result).isEmpty();
		}

		@Test
		void returnsEmptyForProxyWithForeignInvocationHandler() {
			InvocationHandler foreignHandler = (proxy, method, args) -> null;
			var proxy = Proxy.newProxyInstance(
					RdfReader.class.getClassLoader(),
					new Class<?>[]{ MinimalProxy.class },
					foreignHandler
			);

			var result = RdfReader.fromProxy(proxy);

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

			var subject = RdfReader.resolveRootSubject(model, TypedProxy.class);

			assertThat(subject).isEqualTo(VF.createIRI(SUBJECT));
		}

		@Test
		void throwsWhenTypeAnnotationPresentButNoMatchingSubject() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(RDF_TYPE), VF.createIRI("urn:test:type:Other"))
					.build();

			assertThatThrownBy(() -> RdfReader.resolveRootSubject(model, TypedProxy.class))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("No subject found with rdf:type");
		}

		@Test
		void returnsFirstIriSubjectWhenNoTypeAnnotation() {
			var model = new ModelBuilder()
					.subject(SUBJECT)
					.add(VF.createIRI(PRED_NAME), "Alice")
					.build();

			var subject = RdfReader.resolveRootSubject(model, MinimalProxy.class);

			assertThat(subject).isEqualTo(VF.createIRI(SUBJECT));
		}

		@Test
		void returnsBlankNodeWhenOnlyBlankNodeSubjects() {
			var bnode = VF.createBNode("b0");
			var model = new ModelBuilder()
					.subject(bnode)
					.add(VF.createIRI(PRED_NAME), "Alice")
					.build();

			var subject = RdfReader.resolveRootSubject(model, MinimalProxy.class);

			assertThat(subject).isEqualTo(bnode);
		}

		@Test
		void throwsWhenModelIsEmptyAndNoTypeAnnotation() {
			var model = new ModelBuilder().build();

			assertThatThrownBy(() -> RdfReader.resolveRootSubject(model, MinimalProxy.class))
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
			assertThat(annotation.value()).containsExactly("https://www.w3.org/2018/credentials/v1");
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
