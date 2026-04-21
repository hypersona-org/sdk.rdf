package org.hypersona.sdk.rdf.exceptions;

import org.hypersona.sdk.rdf.annotation.Rdf;
import org.hypersona.sdk.rdf.validation.ValidationResult;

import java.io.Serial;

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

    public ValidationResult getResult() {
        return result;
    }
}
