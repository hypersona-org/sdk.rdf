package org.hypersona.sdk.rdf.quarkus;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RdfQuarkusConfigTest {

	private static RdfQuarkusConfig load(Map<String, String> properties) {
		return new SmallRyeConfigBuilder()
				.withMapping(RdfQuarkusConfig.class)
				.withSources(new PropertiesConfigSource(properties, "test", 100))
				.addDiscoveredInterceptors()
				.build()
				.getConfigMapping(RdfQuarkusConfig.class);
	}

	@Test
	void shouldDefaultToNoAliasesNoNativeTypesAndNoContexts() {
		// when
		var config = load(Map.of());

		// then
		assertThat(config.jsonLdAliases()).isEmpty();
		assertThat(config.jsonLdNativeTypes()).isFalse();
		assertThat(config.jsonLdContexts()).isEmpty();
	}

	@Test
	void shouldReadNativeTypesAndQuotedContextUrls() {
		// given
		var properties = Map.of(
				"rdf.json-ld-aliases", "application/lws+json,application/json",
				"rdf.json-ld-native-types", "true",
				"rdf.json-ld-contexts.\"https://www.w3.org/ns/lws/v1\"", "contexts/lws-v1.jsonld",
				"rdf.json-ld-contexts.\"https://www.w3.org/ns/cid/v1\"", "contexts/cid-v1.jsonld");

		// when
		var config = load(properties);

		// then
		assertThat(config.jsonLdAliases()).hasValue(java.util.List.of("application/lws+json", "application/json"));
		assertThat(config.jsonLdNativeTypes()).isTrue();
		assertThat(config.jsonLdContexts()).containsExactlyInAnyOrderEntriesOf(Map.of(
				"https://www.w3.org/ns/lws/v1", "contexts/lws-v1.jsonld",
				"https://www.w3.org/ns/cid/v1", "contexts/cid-v1.jsonld"));
	}

	@Test
	@SuppressWarnings("removal")
	void shouldStillReadTheNamesBefore450WhereTheNewNameIsNotSet() {
		// given
		var properties = Map.of(
				"quarkus.rdf.json-ld-aliases", "application/lws+json",
				"quarkus.rdf.json-ld-native-types", "true",
				"quarkus.rdf.json-ld-contexts.\"https://www.w3.org/ns/lws/v1\"", "contexts/old-lws-v1.jsonld",
				"quarkus.rdf.json-ld-contexts.\"https://www.w3.org/ns/cid/v1\"", "contexts/cid-v1.jsonld",
				"rdf.json-ld-contexts.\"https://www.w3.org/ns/lws/v1\"", "contexts/lws-v1.jsonld");

		// when
		var config = load(properties);

		// then
		assertThat(config.jsonLdAliases()).hasValue(java.util.List.of("application/lws+json"));
		assertThat(config.jsonLdNativeTypes()).isTrue();
		assertThat(config.jsonLdContexts()).containsExactlyInAnyOrderEntriesOf(Map.of(
				"https://www.w3.org/ns/lws/v1", "contexts/lws-v1.jsonld",
				"https://www.w3.org/ns/cid/v1", "contexts/cid-v1.jsonld"));
	}
}
