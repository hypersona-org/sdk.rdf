package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.reader.annotations.Reader;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;

/**
 * An interface to extend an @Rdf proxy with to add a @Reader method to it, allowing proxies that have a @Reader method to be treated in an abstract manner.
 *
 * @see Rdf
 * @see Reader
 */
public interface RdfReaderAware {

    @Reader
    RdfReader getReader();
    
}
