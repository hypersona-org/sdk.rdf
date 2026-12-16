package org.hypersona.sdk.rdf.quarkus;

import io.smallrye.config.FallbackConfigSourceInterceptor;

import io.smallrye.config.ConfigSourceInterceptorContext;

import java.io.Serial;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Reads the {@code quarkus.rdf.*} names of releases before 4.5.0 where a {@code rdf.*} name is not set.
 *
 * <p>{@link RdfQuarkusConfig} moved from {@code quarkus.rdf} to {@code rdf}: Quarkus keeps the {@code quarkus}
 * namespace for its extensions and warns at every start that each {@code quarkus.rdf.*} key is unrecognized, although
 * this library reads it. An application that still sets the old names keeps working, with those warnings, until it
 * renames them.</p>
 *
 * @deprecated only for the old names; set {@code rdf.*} instead. Removed in the next major version.
 */
@Deprecated(since = "4.5.0", forRemoval = true)
public class LegacyRdfConfigNames extends FallbackConfigSourceInterceptor {

    @Serial
    private static final long serialVersionUID = 1L;

    static final String PREFIX = RdfQuarkusConfig.PREFIX + ".";
    private static final String QUARKUS = "quarkus.";
    private static final String LEGACY_PREFIX = QUARKUS + PREFIX;

    public LegacyRdfConfigNames() {
        super(name -> name.startsWith(PREFIX) ? QUARKUS + name : name);
    }

    /**
     * Each old name is also listed under its new name, so a map such as {@code json-ld-contexts} finds its keys.
     */
    @Override
    public Iterator<String> iterateNames(ConfigSourceInterceptorContext context) {
        Set<String> names = new LinkedHashSet<>();
        context.iterateNames().forEachRemaining(name -> {
            names.add(name);
            if (name.startsWith(LEGACY_PREFIX)) {
                names.add(name.substring(QUARKUS.length()));
            }
        });
        return names.iterator();
    }
}
