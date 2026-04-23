package org.hypersona.sdk.rdf.quarkus;

import io.smallrye.config.ConfigMapping;

import java.util.List;
import java.util.Optional;

@ConfigMapping(prefix = "quarkus.rdf")
public interface RdfQuarkusConfig {

    /** Additional media types that should be serialised/deserialised as JSON-LD (e.g. {@code application/lws+json}). */
    Optional<List<String>> jsonLdAliases();
}
