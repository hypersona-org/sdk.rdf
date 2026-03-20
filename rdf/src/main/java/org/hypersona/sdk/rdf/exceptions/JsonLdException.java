package org.hypersona.sdk.rdf.exceptions;

import java.io.Serial;
import org.hypersona.sdk.rdf.jsonld.JsonLdToRdfConverter;
import org.hypersona.sdk.rdf.jsonld.RdfToJsonLdConverter;

/**
 * Thrown by Json-LD converter classes when something goes wrong processing a Json-LD structure.
 *
 * @see JsonLdToRdfConverter
 * @see RdfToJsonLdConverter
 */
/*
  It can extend RuntimeException when RdfException gets removed.
 */
public class JsonLdException extends RuntimeException{

    @Serial
    private static final long serialVersionUID = 777203718270430543L;

    public JsonLdException(String message, Throwable t) {
        super(message, t);
    }

    public JsonLdException(String message) {
        super(message);
    }
}
