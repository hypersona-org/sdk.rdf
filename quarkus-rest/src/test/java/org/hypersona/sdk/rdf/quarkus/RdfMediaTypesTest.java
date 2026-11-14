package org.hypersona.sdk.rdf.quarkus;

import jakarta.ws.rs.core.MediaType;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RdfMediaTypesTest {

	@Nested
	class LwsJson {

		@Test
		void shouldExposeLwsJsonMediaType() {
			// when
			var type = RdfMediaTypes.APPLICATION_LWS_JSON_TYPE;

			// then
			assertThat(RdfMediaTypes.APPLICATION_LWS_JSON).isEqualTo("application/lws+json");
			assertThat(RdfMediaTypes.toMediaTypeString(type)).isEqualTo(RdfMediaTypes.APPLICATION_LWS_JSON);
		}

		@Test
		void shouldNotTreatLwsJsonAsKnownTypeWithoutAlias() {
			// when / then
			assertThat(RdfMediaTypes.KNOWN_TYPES).doesNotContain(RdfMediaTypes.APPLICATION_LWS_JSON);
		}
	}

	@Nested
	class ToRdfFormat {

		@Test
		void returnsTurtleForTextTurtle() {
			var format = RdfMediaTypes.toRdfFormat(RdfMediaTypes.TEXT_TURTLE_TYPE);

			assertThat(format).isEqualTo(RDFFormat.TURTLE);
		}

		@Test
		void returnsNQuadsForApplicationNQuads() {
			var format = RdfMediaTypes.toRdfFormat(RdfMediaTypes.APPLICATION_N_QUADS_TYPE);

			assertThat(format).isEqualTo(RDFFormat.NQUADS);
		}

		@Test
		void returnsRdfXmlForApplicationRdfXml() {
			var format = RdfMediaTypes.toRdfFormat(RdfMediaTypes.APPLICATION_RDF_XML_TYPE);

			assertThat(format).isEqualTo(RDFFormat.RDFXML);
		}

		@Test
		void throwsForJsonLdBecauseItUsesJsonLdToRdfConverter() {
			assertThatThrownBy(() -> RdfMediaTypes.toRdfFormat(RdfMediaTypes.APPLICATION_LD_JSON_TYPE))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("JsonLdToRdfConverter");
		}

		@Test
		void throwsForUnsupportedMediaType() {
			assertThatThrownBy(() -> RdfMediaTypes.toRdfFormat(MediaType.TEXT_PLAIN_TYPE))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("Unsupported");
		}

		@Test
		void throwsForNullMediaType() {
			assertThatThrownBy(() -> RdfMediaTypes.toRdfFormat(null))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("Unsupported");
		}
	}
}
