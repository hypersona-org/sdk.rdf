package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.reader.annotations.Id;
import org.hypersona.sdk.rdf.reader.annotations.JsonLdContext;
import org.hypersona.sdk.rdf.reader.annotations.Predicate;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RdfReaderFromProxyTest {

	private static final String SUBJECT = "urn:test:subject1";
	private static final String PRED_NAME = "urn:test:name";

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
