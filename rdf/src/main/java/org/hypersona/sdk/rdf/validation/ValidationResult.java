package org.hypersona.sdk.rdf.validation;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ValidationResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final ValidationResult VALID = new ValidationResult(List.of());

    private final List<ValidationError> errors;

    private ValidationResult(List<ValidationError> errors) {
        this.errors = List.copyOf(errors);
    }

    public static ValidationResult valid() {
        return VALID;
    }

    public static ValidationResult invalid(List<ValidationError> errors) {
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("errors must not be empty for an invalid result");
        }
        return new ValidationResult(errors);
    }

    public List<ValidationError> errors() {
        return errors;
    }

    public boolean isValid() {
        return errors.isEmpty();
    }

    public boolean isInvalid() {
        return !errors.isEmpty();
    }

    public String summary() {
        return errors.stream()
                .map(e -> "[%s] %s: %s".formatted(e.kind(), e.path(), e.message()))
                .collect(Collectors.joining("; "));
    }

    public ValidationResult withPathPrefix(String prefix) {
        var prefixed = errors.stream()
                .map(e -> new ValidationError(prefix + e.path(), e.message(), e.kind(), e.cause()))
                .toList();
        return new ValidationResult(prefixed);
    }

    public ValidationResult merge(ValidationResult other) {
        var combined = Stream.concat(errors.stream(), other.errors.stream()).toList();
        return new ValidationResult(combined);
    }
}
