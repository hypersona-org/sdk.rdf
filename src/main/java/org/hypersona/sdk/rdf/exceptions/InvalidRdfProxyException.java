package org.hypersona.sdk.rdf.exceptions;

import java.io.Serial;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;

/**
 * Thrown by the 'validate' method of an @Rdf proxy (if any) when the proxy is found to be invalid.
 *
 * @see Rdf
 */
public class InvalidRdfProxyException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 3338087622581973561L;

    public InvalidRdfProxyException(String message, Throwable t) {
        super(message, t);
    }

    public InvalidRdfProxyException(String message) {
        super(message);
    }
}
