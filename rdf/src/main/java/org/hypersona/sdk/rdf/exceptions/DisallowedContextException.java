package org.hypersona.sdk.rdf.exceptions;

import java.io.Serial;
import org.hypersona.sdk.rdf.jsonld.WhitelistDocumentLoader;

/**
 * Thrown by a WhitelistDocumentLoader if a document URI doesn't match against any of the patterns in the whitelist.
 *
 * @see WhitelistDocumentLoader
 */
public class DisallowedContextException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 5409400433077048291L;

    public DisallowedContextException(String message) {
        super(message);
    }
}
