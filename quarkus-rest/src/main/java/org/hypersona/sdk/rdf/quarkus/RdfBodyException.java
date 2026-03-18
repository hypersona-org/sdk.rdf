package org.hypersona.sdk.rdf.quarkus;

/**
 * Thrown when RDF body parsing or writing fails.
 */
public class RdfBodyException extends RuntimeException {

	public RdfBodyException(String message, Throwable cause) {
		super(message, cause);
	}

	public RdfBodyException(String message) {
		super(message);
	}
}
