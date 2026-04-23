package org.hypersona.sdk.rdf.quarkus;

import io.smallrye.config.SmallRyeConfigBuilder;
import io.smallrye.config.SmallRyeConfigBuilderCustomizer;

/**
 * Registers RdfQuarkusConfig with SmallRye Config so Quarkus recognises
 * quarkus.rdf.* keys at build time and suppresses "unrecognized key" warnings.
 */
public class RdfSmallRyeConfigBuilderCustomizer implements SmallRyeConfigBuilderCustomizer {

    @Override
    public void configBuilder(SmallRyeConfigBuilder builder) {
        builder.withMapping(RdfQuarkusConfig.class);
    }
}
