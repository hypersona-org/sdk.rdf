package org.hypersona.sdk.rdf.quarkus;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Plain {@link RdfQuarkusConfig} for tests that run without a Quarkus container. */
record TestRdfConfig(Optional<List<String>> jsonLdAliases, boolean jsonLdNativeTypes,
		Map<String, String> jsonLdContexts) implements RdfQuarkusConfig {

	static TestRdfConfig defaults() {
		return new TestRdfConfig(Optional.empty(), false, Map.of());
	}
}
