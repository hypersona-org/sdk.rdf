package org.hypersona.sdk.rdf.quarkus;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.Getter;
import org.eclipse.microprofile.config.ConfigProvider;

/**
 * Quarkus configuration for RDF REST integration.
 */
@Getter
@ApplicationScoped
public class RdfQuarkusConfig {

	private static final String JSON_LD_OVER_JSON_PROP = "quarkus.rdf.json-ld-over-json";
	private final boolean jsonLdOverJson;

	public RdfQuarkusConfig() {
		this.jsonLdOverJson = ConfigProvider.getConfig()
				.getOptionalValue(JSON_LD_OVER_JSON_PROP, Boolean.class)
				.orElse(false);
	}
}
