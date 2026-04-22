package org.hypersona.sdk.rdf.quarkus;

import io.quarkus.runtime.configuration.ConfigurationException;
import lombok.Getter;
import org.eclipse.microprofile.config.ConfigProvider;

/**
 * Quarkus configuration for RDF REST integration.
 */
@Getter
public class RdfQuarkusConfig {

	private static final String JSON_LD_OVER_JSON_PROP = "quarkus.rdf.json-ld-over-json";
	private final boolean jsonLdOverJson;

	public RdfQuarkusConfig() {
		try {
			var config = ConfigProvider.getConfig();
			this.jsonLdOverJson = config
					.getOptionalValue(JSON_LD_OVER_JSON_PROP, Boolean.class)
					.orElse(false);
		} catch (Exception e) {
			throw new ConfigurationException("Failed to load RDF Quarkus configuration", e);
		}
	}
}
