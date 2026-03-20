package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * An interface that represents an RDF quad. Can be used with the RdfReader.
 *
 * @see RdfReader
 */
public interface Quad {

    /**
     * The quad's subject
     */
    Resource getSubject();

    /**
     * The quad's object as a string value
     */
    String getString();

    /**
     * The language of the quad's object as a language-tagged literal value
     */
    Optional<String> getLanguage();

    /**
     * The quad's object as a DateTime value
     */
    OffsetDateTime getDateTime();

    /**
     * The quad's object
     */
    Value getObject();

    /**
     * The quad's object as an integer value
     */
    int getInt();

    /**
     * The quad's object as a boolean value
     */
    boolean getBoolean();
}