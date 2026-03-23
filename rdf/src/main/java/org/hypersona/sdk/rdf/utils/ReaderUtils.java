package org.hypersona.sdk.rdf.utils;

import org.hypersona.sdk.rdf.reader.Quad;
import org.hypersona.sdk.rdf.reader.Query;
import org.hypersona.sdk.rdf.reader.RdfProxy;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Utility class for working with RDF proxies
 */
public class ReaderUtils {

    ReaderUtils() {}

    /**
     * Reads a string value by predicate.
     *
     * @return the string, or null if there's no value associated with the predicate
     */
    public static String getString(RdfProxy proxy, String predicate) {
        return getQuadValue(proxy, Query.predicate(predicate), Quad::getString)
                .orElse(null);
    }

    /**
     * Reads a string value by predicate for a specific subject.
     *
     * @return the string, or null if there's no value associated with the predicate
     */
    public static String getString(RdfProxy proxy, String id, String predicate) {
        return getQuadValue(proxy, Query.subjectAndPredicate(id, predicate), Quad::getString)
                .orElse(null);
    }

    /**
     * Reads the language value of a language-tagged literally by predicate for a specific subject.
     *
     * @return the language value represented as a string, or null if there's no value associated with the predicate
     */
    public static String getLang(RdfProxy proxy, String id, String predicate) {
        return getQuadValue(proxy, Query.subjectAndPredicate(id, predicate), Quad::getLanguage)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .orElse(null);
    }

    /**
     * Reads a list of multiple string values by predicate.
     *
     * @return the list of strings, which will be empty if there's not a single value associated with the predicate
     */
    public static List<String> getStrings(RdfProxy proxy, String predicate) {
        return proxy.getQuads(Query.predicate(predicate))
                .stream()
                .map(Quad::getString)
                .toList();
    }

    private static <T> Optional<T> getQuadValue(RdfProxy proxy, Query query, Function<Quad, T> func) {
        return proxy.getQuad(query)
                     .map(func);
    }
}
