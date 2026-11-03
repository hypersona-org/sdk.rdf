package org.hypersona.sdk.rdf.validation;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;

import java.io.Serializable;

/**
 * One validation problem.
 *
 * @param property the {@code hsd:Property} that failed, or {@code null} for proxy validation
 * @param focus    the node that was checked, or {@code null} for proxy validation
 * @param value    the offending value, or {@code null} when the problem is a missing value
 */
public record ValidationError(
        String path,
        String message,
        ErrorKind kind,
        Throwable cause,
        IRI property,
        Resource focus,
        Value value
) implements Serializable {

    public ValidationError(String path, String message, ErrorKind kind, Throwable cause) {
        this(path, message, kind, cause, null, null, null);
    }

    ValidationError withPath(String newPath) {
        return new ValidationError(newPath, message, kind, cause, property, focus, value);
    }
}
