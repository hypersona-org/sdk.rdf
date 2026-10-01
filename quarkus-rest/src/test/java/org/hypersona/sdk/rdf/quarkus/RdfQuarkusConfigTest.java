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
				.build()
				.getConfigMapping(RdfQuarkusConfig.class);
	}

	@Test
	void shouldDefaultToNoAliasesNoNativeTypes() {
		// when
		var config = load(Map.of());

		// then
		assertThat(config.jsonLdAliases()).isEmpty();
		assertThat(config.jsonLdNativeTypes()).isFalse();
	}

	@Test
	void shouldReadAliasesAndNativeTypes() {
		// given
		var properties = Map.of(
				"quarkus.rdf.json-ld-aliases", "application/lws+json,application/json",
				"quarkus.rdf.json-ld-native-types", "true");

		// when
		var config = load(properties);

		// then
		assertThat(config.jsonLdAliases()).hasValue(java.util.List.of("application/lws+json", "application/json"));
		assertThat(config.jsonLdNativeTypes()).isTrue();
	}
}
