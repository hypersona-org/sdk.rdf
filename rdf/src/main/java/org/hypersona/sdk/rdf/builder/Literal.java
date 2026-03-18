package org.hypersona.sdk.rdf.builder;

import org.hypersona.sdk.rdf.reader.RdfReader;

/**
 * A data structure representing an RDF Literal value, which can be passed in as a value to an RdfReader.
 *
 * @see <a href="https://www.w3.org/TR/rdf11-concepts/#section-Graph-Literal">Rdf 1.1 Concepts: Literals</a>
 * @see RdfReader
 */
public record Literal(String value, String lang, String datatype) {

    /**
     * A language-tagged string literal.
     */
    public static Literal lang(String value, String lang) {
        if(value != null) {
            return new Literal(value, lang, "http://www.w3.org/1999/02/22-rdf-syntax-ns#langString");
        }
        return null;
    }

    /**
     * A datatype IRI literal.
     */
    public static Literal datatype(String value, String datatype) {
        if(value != null) {
            return new Literal(value, null, datatype);
        }
        return null;
    }
    
}
