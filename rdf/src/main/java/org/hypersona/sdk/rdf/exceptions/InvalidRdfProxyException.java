package org.hypersona.sdk.rdf.exceptions;

import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.validation.ErrorKind;
import org.hypersona.sdk.rdf.validation.ValidationError;
import org.hypersona.sdk.rdf.validation.ValidationResult;

import java.io.Serial;
import java.util.List;

/**
 * Thrown by the 'validate' method of an @Rdf proxy (if any) when the proxy is found to be invalid.
 *
 * @see Rdf
 */
public class InvalidRdfProxyException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 3338087622581973561L;

    private final ValidationResult result;

    public InvalidRdfProxyException(ValidationResult result) {
        super(result.summary());
        this.result = result;
    }

    public InvalidRdfProxyException(String message, Throwable t) {
        super(message, t);
        this.result = ValidationResult.invalid(List.of(
                new ValidationError("", message, ErrorKind.UNPARSEABLE, t)));
    }

    public InvalidRdfProxyException(String message) {
        super(message);
        this.result = ValidationResult.invalid(List.of(
                new ValidationError("", message, ErrorKind.MISSING, null)));
    }

    public ValidationResult getResult() {
        return result;
    }
}
