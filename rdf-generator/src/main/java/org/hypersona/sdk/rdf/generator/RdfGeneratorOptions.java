package org.hypersona.sdk.rdf.generator;

import java.util.Objects;

/**
 * Configuration for {@link RdfGenerator}: package name and per-output toggles.
 *
 * <p>Use {@link #builder()} for ergonomics:
 * <pre>{@code
 * var options = RdfGeneratorOptions.builder("com.example.domain")
 *         .generateJsonLdContexts(true)
 *         .generateJsonSchema(true)
 *         .build();
 * var generator = new RdfGenerator(options);
 * }</pre>
 *
 * <p>Output paths are passed to {@link RdfGenerator#generate}; they belong to the
 * runtime invocation, not the generator's configuration.
 */
public record RdfGeneratorOptions(
        String packageName,
        boolean generateJsonLdContexts,
        boolean generateSetters,
        boolean generateJsonSchema) {

    public RdfGeneratorOptions {
        Objects.requireNonNull(packageName, "packageName");
    }

    public static Builder builder(String packageName) {
        return new Builder(packageName);
    }

    public static final class Builder {

        private final String packageName;
        private boolean generateJsonLdContexts = false;
        private boolean generateSetters = false;
        private boolean generateJsonSchema = false;

        private Builder(String packageName) {
            this.packageName = Objects.requireNonNull(packageName, "packageName");
        }

        public Builder generateJsonLdContexts(boolean value) {
            this.generateJsonLdContexts = value;
            return this;
        }

        public Builder generateSetters(boolean value) {
            this.generateSetters = value;
            return this;
        }

        public Builder generateJsonSchema(boolean value) {
            this.generateJsonSchema = value;
            return this;
        }

        public RdfGeneratorOptions build() {
            return new RdfGeneratorOptions(
                    packageName, generateJsonLdContexts, generateSetters, generateJsonSchema);
        }
    }
}
