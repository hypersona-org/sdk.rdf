package org.hypersona.sdk.rdf.jsonld;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The values of one property, in the order they came, each once. Adding one takes the same time however many there are:
 * a few are compared one by one, and more are looked up under a text that is equal exactly when the JSON values are.
 */
final class DistinctValues {

    private static final int SCAN_LIMIT = 16;

    private final List<Object> items = new ArrayList<>();
    private Set<String> seen;

    void addIfAbsent(Object value) {
        if (seen == null) {
            if (!items.contains(value)) {
                append(value);
            }
        } else if (seen.add(equalityKey(value))) {
            items.add(value);
        }
    }

    /** Adds {@code value} also when it is there already. */
    void append(Object value) {
        items.add(value);
        if (seen != null) {
            seen.add(equalityKey(value));
        } else if (items.size() > SCAN_LIMIT) {
            seen = new HashSet<>();
            items.forEach(item -> seen.add(equalityKey(item)));
        }
    }

    List<Object> asList() {
        return Collections.unmodifiableList(items);
    }

    /**
     * Equal JSON values have equal keys: the keys of an object are sorted, as {@link Map#equals} ignores their order, and
     * a number is its own text, as {@link java.math.BigDecimal#equals} tells 1.0 from 1.00. A set of strings stays fast
     * when their hash codes collide.
     */
    private static String equalityKey(Object value) {
        StringBuilder key = new StringBuilder();
        appendEqualityKey(value, key);
        return key.toString();
    }

    private static void appendEqualityKey(Object value, StringBuilder key) {
        switch (value) {
            case null -> key.append('N');
            case Map<?, ?> object -> {
                String[] names = object.keySet().toArray(String[]::new);
                Arrays.sort(names);
                key.append('{');
                for (String name : names) {
                    appendLengthPrefixed(name, key);
                    appendEqualityKey(object.get(name), key);
                }
                key.append('}');
            }
            case Collection<?> array -> {
                key.append('[');
                array.forEach(item -> appendEqualityKey(item, key));
                key.append(']');
            }
            case String string -> appendLengthPrefixed(string, key);
            case Boolean truth -> key.append(truth.booleanValue() ? 'T' : 'F');
            default -> key.append('n').append(value).append(';');
        }
    }

    private static void appendLengthPrefixed(String string, StringBuilder key) {
        key.append(string.length()).append('"').append(string);
    }
}
