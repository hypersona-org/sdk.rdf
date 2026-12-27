package org.hypersona.sdk.rdf.jsonld;

import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.hypersona.sdk.rdf.ContextUris;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The SDK as it was on Titanium JSON-LD 1.7.0 (source set {@code titanium17}), in a class loader of its own. Quads and
 * failures are as {@code Titanium17} describes them.
 */
final class Titanium17Reference {

    /** The contexts the test fixtures hold, by address. */
    static final Map<String, String> CONTEXTS = Map.of(
            ContextUris.CID_V1, resource("/jsonld-context/cid-v1.jsonld"),
            ContextUris.SCHEMA_ORG, resource("/jsonld-context/schema-org.jsonld"),
            ContextUris.CREDENTIALS_V2, resource("/jsonld-context/credentials-v2.jsonld"),
            ContextUris.CREDENTIALS_EXAMPLES_V2, resource("/jsonld-context/credentials-examples-v2.jsonld"));

    private static final Class<?> TITANIUM_17 = load();

    private Titanium17Reference() {}

    static Object toRdf(String json) {
        return toRdf(json, CONTEXTS, Map.of());
    }

    static Object toRdf(String json, Map<String, String> documents, Map<String, String> options) {
        return call("toRdf", MethodType.methodType(Object.class, String.class, Map.class, Map.class),
                json, documents, options);
    }

    static String fromRdf(List<List<String>> quads, boolean useNativeTypes) {
        return (String) call("fromRdf", MethodType.methodType(String.class, List.class, boolean.class),
                quads, useNativeTypes);
    }

    static String frame(String json, String frame) {
        return (String) call("frame", MethodType.methodType(String.class, String.class, String.class, Map.class),
                json, frame, CONTEXTS);
    }

    static String compact(String json, String context, String base) {
        return (String) call("compact",
                MethodType.methodType(String.class, String.class, String.class, String.class, Map.class),
                json, context, base, CONTEXTS);
    }

    /** A statement as the quad Titanium 1.7 makes of it. */
    static List<String> quad(Statement statement) {
        var literal = statement.getObject() instanceof Literal value ? value : null;
        return Arrays.asList(
                name(statement.getSubject()),
                statement.getPredicate().stringValue(),
                name(statement.getObject()),
                literal == null ? null : literal.getDatatype().stringValue(),
                literal == null ? null : literal.getLanguage().orElse(null),
                null,
                statement.getContext() == null ? null : name(statement.getContext()));
    }

    private static String name(Value value) {
        return value.isBNode() ? "_:" + value.stringValue() : value.stringValue();
    }

    private static Object call(String method, MethodType type, Object... arguments) {
        var thread = Thread.currentThread();
        var before = thread.getContextClassLoader();
        // jakarta.json finds its provider through the context class loader.
        thread.setContextClassLoader(TITANIUM_17.getClassLoader());
        try {
            return MethodHandles.lookup().findStatic(TITANIUM_17, method, type).invokeWithArguments(arguments);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        } finally {
            thread.setContextClassLoader(before);
        }
    }

    private static Class<?> load() {
        var classpath = Arrays.stream(System.getProperty("titanium17.classpath").split(File.pathSeparator))
                .map(Titanium17Reference::url)
                .toArray(URL[]::new);
        var loader = new URLClassLoader("titanium17", classpath, ClassLoader.getPlatformClassLoader());
        try {
            return loader.loadClass("org.hypersona.sdk.rdf.titanium17.Titanium17");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static URL url(String path) {
        try {
            return new File(path).toURI().toURL();
        } catch (MalformedURLException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String resource(String path) {
        try (var in = Titanium17Reference.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
