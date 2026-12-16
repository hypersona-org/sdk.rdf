package org.hypersona.sdk.rdf.quarkus;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The {@code rdf.*} configuration of the Quarkus integration. Before 4.5.0 the names began with {@code quarkus.rdf};
 * those are still read where the {@code rdf.*} name is not set ({@link LegacyRdfConfigNames}), but Quarkus reports
 * every {@code quarkus.rdf.*} key as unrecognized at start, because the {@code quarkus} namespace belongs to its
 * extensions.
 */
@ConfigMapping(prefix = RdfQuarkusConfig.PREFIX)
public interface RdfQuarkusConfig {

    /** The prefix of every name this library reads. */
    String PREFIX = "rdf";

    /** Additional media types that should be serialised/deserialised as JSON-LD (e.g. {@code application/lws+json}). */
    Optional<List<String>> jsonLdAliases();

    /**
     * When {@code true}, JSON-LD output written by {@link RdfMessageBodyWriter} emits {@code xsd:integer},
     * {@code xsd:double} and {@code xsd:boolean} literals as JSON numbers and booleans
     * ({@code rdf.json-ld-native-types}, default {@code false}).
     */
    @WithDefault("false")
    boolean jsonLdNativeTypes();

    /**
     * JSON-LD context documents bundled on the classpath, keyed by context URL
     * ({@code rdf.json-ld-contexts."https\://www.w3.org/ns/lws/v1"=contexts/lws-v1.jsonld}).
     * Values are classpath resource paths. The {@code rdf-quarkus} producers resolve these URLs from the classpath
     * for both reading and writing; any other context URL fails to load, and nothing is fetched over the network.
     */
    Map<String, String> jsonLdContexts();
}
