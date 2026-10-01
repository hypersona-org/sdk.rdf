package org.hypersona.sdk.rdf.quarkus;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.List;
import java.util.Optional;

@ConfigMapping(prefix = "quarkus.rdf")
public interface RdfQuarkusConfig {

    /** Additional media types that should be serialised/deserialised as JSON-LD (e.g. {@code application/lws+json}). */
    Optional<List<String>> jsonLdAliases();

    /**
     * When {@code true}, JSON-LD output written by {@link RdfMessageBodyWriter} emits {@code xsd:integer},
     * {@code xsd:double} and {@code xsd:boolean} literals as JSON numbers and booleans
     * ({@code quarkus.rdf.json-ld-native-types}, default {@code false}).
     */
    @WithDefault("false")
    boolean jsonLdNativeTypes();
}
