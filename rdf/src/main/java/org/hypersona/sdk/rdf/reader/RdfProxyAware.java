package org.hypersona.sdk.rdf.reader;

import org.hypersona.sdk.rdf.reader.annotations.RdfProxy;
import org.hypersona.sdk.rdf.reader.annotations.Rdf;

/**
 * An interface to extend an @Rdf proxy with to add a @RdfProxy method to it, allowing proxies that have a @RdfProxy method to be treated in an abstract manner.
 *
 * @see Rdf
 * @see org.hypersona.sdk.rdf.reader.annotations.RdfProxy
 */
public interface RdfProxyAware {

    @RdfProxy
    org.hypersona.sdk.rdf.reader.RdfProxy getReader();

}
