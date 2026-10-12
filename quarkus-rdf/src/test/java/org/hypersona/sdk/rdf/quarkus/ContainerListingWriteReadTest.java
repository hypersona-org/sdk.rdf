package org.hypersona.sdk.rdf.quarkus;

import jakarta.enterprise.inject.Instance;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedHashMap;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.util.Models;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.hypersona.sdk.rdf.annotation.Id;
import org.hypersona.sdk.rdf.annotation.JsonLdContext;
import org.hypersona.sdk.rdf.annotation.Predicate;
import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.annotation.Type;
import org.hypersona.sdk.rdf.proxy.RdfProxy;
import org.hypersona.sdk.rdf.proxy.RdfProxyAware;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.lang.annotation.Annotation;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * End-to-end regression test for the Linked Web Storage container listing use case (LWS draft §8.1): an
 * {@code @Rdf} listing with nested items, served through {@link RdfProducers} and {@link RdfMessageBodyWriter} with a
 * bundled classpath context, native JSON types and JSON-LD media type aliases.
 */
class ContainerListingWriteReadTest {

	static final String LWS_CONTEXT = "https://www.w3.org/ns/lws/v1";
	static final String LWS = "https://www.w3.org/ns/lws#";
	static final String XSD_INTEGER = "http://www.w3.org/2001/XMLSchema#integer";
	static final String XSD_DATE_TIME = "http://www.w3.org/2001/XMLSchema#dateTime";
	static final String RDF_TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
	static final String CUSTOM_TYPE = "http://example.org/customType";
	static final String CONTAINER_ID = "https://h/s/1/root/c/";

	@Rdf
	@Type(LWS + "Container")
	@JsonLdContext(LWS_CONTEXT)
	interface ContainerListing extends RdfProxyAware {
		@Id String getId();

		@Predicate(value = LWS + "totalItems", datatype = XSD_INTEGER)
		void setTotalItems(long totalItems);

		@Predicate(LWS + "items")
		void setItems(List<ContainerItem> items);
	}

	@Rdf
	interface ContainerItem {
		@Id String getId();

		@Predicate(RDF_TYPE)
		void setTypes(List<URI> types);

		@Predicate(LWS + "format")
		void setFormat(String format);

		@Predicate(value = LWS + "size", datatype = XSD_INTEGER)
		void setSize(long size);

		@Predicate(value = LWS + "modified", datatype = XSD_DATE_TIME)
		void setModified(Instant modified);
	}

	private final RdfProducers producers = new RdfProducers();
	private final RdfQuarkusConfig config = new TestRdfConfig(
			Optional.of(List.of(RdfMediaTypes.APPLICATION_LWS_JSON, "application/json")),
			true,
			Map.of(LWS_CONTEXT, "contexts/lws-test-v1.jsonld"));
	private final RdfBodyHandler bodyHandler = producers.rdfBodyHandler(
			producers.jsonLdToRdfConverter(config), producers.rdfToJsonLdConverter(config));
	private final RdfMessageBodyWriter writer = new RdfMessageBodyWriter(bodyHandler, noResolver(), config);
	private final RdfMessageBodyReader reader = new RdfMessageBodyReader(bodyHandler, config);

	@SuppressWarnings("unchecked")
	private static Instance<JsonLdContextResolver> noResolver() {
		Instance<JsonLdContextResolver> instance = mock(Instance.class);
		when(instance.isUnsatisfied()).thenReturn(true);
		return instance;
	}

	static ContainerItem item(String id, long size, String format, String... types) {
		var item = RdfProxy.create(ContainerItem.class, id);
		item.setTypes(java.util.Arrays.stream(types).map(URI::create).toList());
		item.setFormat(format);
		item.setSize(size);
		item.setModified(Instant.parse("2025-11-24T12:00:00Z"));
		return item;
	}

	static ContainerListing listing(ContainerItem... items) {
		var listing = RdfProxy.create(ContainerListing.class, CONTAINER_ID);
		listing.setTotalItems(items.length);
		listing.setItems(List.of(items));
		return listing;
	}

	static ContainerListing twoItemListing() {
		return listing(
				item(CONTAINER_ID + "a", 47, "text/plain", LWS + "DataResource"),
				item(CONTAINER_ID + "b/", 12, "application/json", LWS + "DataResource", CUSTOM_TYPE));
	}

	private String write(Object entity, MediaType mediaType, MultivaluedHashMap<String, Object> headers) throws Exception {
		var output = new ByteArrayOutputStream();
		writer.writeTo(entity, entity.getClass(), ContainerListing.class, new Annotation[0], mediaType, headers, output);
		return output.toString(StandardCharsets.UTF_8);
	}

	private String write(Object entity, MediaType mediaType) throws Exception {
		return write(entity, mediaType, new MultivaluedHashMap<>());
	}

	private static JsonObject json(String value) {
		return Json.createReader(new StringReader(value)).readObject();
	}

	private static Model model(Object proxy) {
		return RdfProxy.fromProxy(proxy).orElseThrow().getModel();
	}

	@Nested
	class JsonLd {

		@Test
		void shouldWriteLwsContainerListing() throws Exception {
			// given
			var listing = twoItemListing();

			// when
			var body = write(listing, RdfMediaTypes.APPLICATION_LWS_JSON_TYPE);

			// then
			var actual = json(body);
			assertThat(actual.get("@context")).isEqualTo(Json.createArrayBuilder().add(LWS_CONTEXT).build());
			assertThat(actual.getString("id")).isEqualTo(CONTAINER_ID);
			assertThat(actual.getString("type")).isEqualTo("Container");
			assertThat(actual.get("totalItems")).isEqualTo(Json.createValue(2));
			assertThat(actual.getJsonArray("items")).containsExactlyInAnyOrder(
					json("""
							{"id": "https://h/s/1/root/c/a", "type": "DataResource", "format": "text/plain",
							 "size": 47, "modified": "2025-11-24T12:00:00Z"}"""),
					json("""
							{"id": "https://h/s/1/root/c/b/", "type": ["DataResource", "http://example.org/customType"],
							 "format": "application/json", "size": 12, "modified": "2025-11-24T12:00:00Z"}"""));
			assertThat(actual.keySet()).containsExactlyInAnyOrder("@context", "id", "type", "totalItems", "items");
		}

		/**
		 * RDF cannot state an empty set, so the writer's generated frame omits {@code items} for an empty container.
		 * A {@link JsonLdFrameResolver} with {@code "items": {"@default": []}} restores it (see {@link FrameResolver}).
		 */
		@Test
		void shouldOmitItemsForEmptyContainerWithGeneratedFrame() throws Exception {
			// given
			var listing = listing();

			// when
			var actual = json(write(listing, RdfMediaTypes.APPLICATION_LWS_JSON_TYPE));

			// then
			assertThat(actual.get("totalItems")).isEqualTo(Json.createValue(0));
			assertThat(actual).doesNotContainKey("items");
		}

		@Test
		void shouldWriteEmptyItemsArrayWithFrameDefault() {
			// given
			var converter = producers.rdfToJsonLdConverter(config);
			var frame = Json.createObjectBuilder()
					.add("@context", Json.createArrayBuilder().add(LWS_CONTEXT))
					.add("@id", CONTAINER_ID)
					.add("items", Json.createObjectBuilder().add("@default", Json.createArrayBuilder()))
					.build();

			// when
			var empty = converter.convert(model(listing()), frame).asJsonObject();
			var two = converter.convert(model(twoItemListing()), frame).asJsonObject();

			// then
			assertThat(empty.getJsonArray("items")).isEmpty();
			assertThat(two.getJsonArray("items")).hasSize(2);
			assertThat(two.get("totalItems")).isEqualTo(Json.createValue(2));
		}

		@Test
		void shouldKeepSingleItemAsArray() throws Exception {
			// given
			var listing = listing(item(CONTAINER_ID + "a", 47, "text/plain", LWS + "DataResource"));

			// when
			var actual = json(write(listing, RdfMediaTypes.APPLICATION_LWS_JSON_TYPE));

			// then
			assertThat(actual.get("items").getValueType()).isEqualTo(jakarta.json.JsonValue.ValueType.ARRAY);
			assertThat(actual.getJsonArray("items")).hasSize(1);
			assertThat(actual.get("totalItems")).isEqualTo(Json.createValue(1));
		}

		@Test
		void shouldWriteSameBodyForEveryJsonLdMediaType() throws Exception {
			// given
			var listing = twoItemListing();
			var expected = json(write(listing, RdfMediaTypes.APPLICATION_LWS_JSON_TYPE));
			var mediaTypes = List.of(
					RdfMediaTypes.APPLICATION_LD_JSON_TYPE,
					MediaType.APPLICATION_JSON_TYPE,
					MediaType.valueOf("application/ld+json; profile=\"https://www.w3.org/ns/lws/v1\""),
					MediaType.valueOf("application/lws+json; charset=UTF-8"));

			for (var mediaType : mediaTypes) {
				// when
				var writeable = writer.isWriteable(listing.getClass(), ContainerListing.class, new Annotation[0], mediaType);
				var actual = json(write(listing, mediaType));

				// then
				assertThat(writeable).as("writeable as %s", mediaType).isTrue();
				assertThat(actual).as("body for %s", mediaType).isEqualTo(expected);
			}
		}

		@Test
		void shouldLeaveContentTypeToJaxRs() throws Exception {
			// given
			var headers = new MultivaluedHashMap<String, Object>();

			// when
			write(twoItemListing(), MediaType.valueOf("application/ld+json; profile=\"https://www.w3.org/ns/lws/v1\""),
					headers);

			// then
			assertThat(headers).isEmpty();
		}

		@Test
		void shouldReadWrittenListingBackThroughBundledContext() throws Exception {
			// given
			var listing = twoItemListing();
			var body = write(listing, RdfMediaTypes.APPLICATION_LWS_JSON_TYPE);

			// when
			@SuppressWarnings({"unchecked", "rawtypes"})
			var read = reader.readFrom((Class) ContainerListing.class, ContainerListing.class, new Annotation[0],
					RdfMediaTypes.APPLICATION_LWS_JSON_TYPE, new MultivaluedHashMap<>(),
					new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));

			// then
			assertThat(((ContainerListing) read).getId()).isEqualTo(CONTAINER_ID);
			assertThat(Models.isomorphic(model(read), model(listing))).isTrue();
		}
	}

	@Nested
	class OtherFormats {

		@Test
		void shouldWriteTurtle() throws Exception {
			// given
			var listing = twoItemListing();

			// when
			var body = write(listing, RdfMediaTypes.TEXT_TURTLE_TYPE);

			// then
			var parsed = Rio.parse(new StringReader(body), RDFFormat.TURTLE);
			assertThat(Models.isomorphic(parsed, model(listing))).isTrue();
		}

		@Test
		void shouldWriteNQuads() throws Exception {
			// given
			var listing = twoItemListing();

			// when
			var body = write(listing, RdfMediaTypes.APPLICATION_N_QUADS_TYPE);

			// then
			var parsed = Rio.parse(new StringReader(body), RDFFormat.NQUADS);
			assertThat(Models.isomorphic(parsed, model(listing))).isTrue();
		}
	}

	/** Listings framed through a {@link JsonLdFrameResolver} that defaults {@code items} to an empty array. */
	@Nested
	class FrameResolver {

		static final JsonLdFrameResolver LISTING_FRAME = (rdfType, model, context) -> {
			if (rdfType != ContainerListing.class) {
				return Optional.empty();
			}
			return Optional.of(Json.createObjectBuilder()
					.add("@context", context.asJson())
					.add("id", model.getIdResource().stringValue())
					.add("type", "Container")
					.add("items", Json.createObjectBuilder().add("@default", Json.createArrayBuilder()))
					.build());
		};

		@SuppressWarnings("unchecked")
		private final RdfMessageBodyWriter framedWriter = new RdfMessageBodyWriter(bodyHandler, noResolver(),
				frameResolver(), config);

		@SuppressWarnings("unchecked")
		private static Instance<JsonLdFrameResolver> frameResolver() {
			Instance<JsonLdFrameResolver> instance = mock(Instance.class);
			when(instance.isUnsatisfied()).thenReturn(false);
			when(instance.get()).thenReturn(LISTING_FRAME);
			return instance;
		}

		private JsonObject writeFramed(Object entity) throws Exception {
			var output = new ByteArrayOutputStream();
			framedWriter.writeTo(entity, entity.getClass(), ContainerListing.class, new Annotation[0],
					RdfMediaTypes.APPLICATION_LWS_JSON_TYPE, new MultivaluedHashMap<>(), output);
			return json(output.toString(StandardCharsets.UTF_8));
		}

		@Test
		void shouldWriteEmptyItemsArrayForEmptyContainer() throws Exception {
			// when
			var actual = writeFramed(listing());

			// then
			assertThat(actual).isEqualTo(json("""
					{"@context": ["https://www.w3.org/ns/lws/v1"], "id": "https://h/s/1/root/c/", "type": "Container",
					 "totalItems": 0, "items": []}"""));
		}

		@Test
		void shouldWriteSameListingAsGeneratedFrame() throws Exception {
			// given
			var listing = twoItemListing();

			// when
			var framed = writeFramed(listing);

			// then
			assertThat(framed).isEqualTo(json(write(listing, RdfMediaTypes.APPLICATION_LWS_JSON_TYPE)));
			assertThat(framed.get("@context")).isEqualTo(Json.createArrayBuilder().add(LWS_CONTEXT).build());
			assertThat(framed.get("totalItems")).isEqualTo(Json.createValue(2));
			assertThat(framed.getJsonArray("items")).hasSize(2);
		}

		@Test
		void shouldKeepSingleItemAsArray() throws Exception {
			// given
			var listing = listing(item(CONTAINER_ID + "a", 47, "text/plain", LWS + "DataResource"));

			// when
			var actual = writeFramed(listing);

			// then
			assertThat(actual.getJsonArray("items")).containsExactly(json("""
					{"id": "https://h/s/1/root/c/a", "type": "DataResource", "format": "text/plain",
					 "size": 47, "modified": "2025-11-24T12:00:00Z"}"""));
			assertThat(actual.get("totalItems")).isEqualTo(Json.createValue(1));
		}
	}
}
