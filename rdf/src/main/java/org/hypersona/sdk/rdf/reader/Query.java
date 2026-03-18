package org.hypersona.sdk.rdf.reader;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import lombok.Builder;
import lombok.Getter;

/**
 * Represents a query over an RDF dataset, which can be passed to an RdfReader.
 *
 * @see RdfReader
 */
@Getter
@Builder
public class Query {
    private static ValueFactory vf = SimpleValueFactory.getInstance();
    
    private Resource id;
    private IRI predicate;
    private Value object;

    /**
     * Builds a query by predicate.
     */
    public static Query predicate(String predicate) {
        return Query.builder()
                    .predicate(vf.createIRI(predicate))
                    .build();
    }

    /**
     * Builds a query by predicate and object.
     */
    public static Query predicateAndObjectIri(String predicate, String object) {
        return Query.builder()
                    .predicate(vf.createIRI(predicate))
                    .object(vf.createIRI(object))
                    .build();
    }

    /**
     * Builds a query by subject and predicate.
     */
    public static Query subjectAndPredicate(Resource id, String predicate) {
        return Query.builder()
                    .id(id)
                    .predicate(vf.createIRI(predicate))
                    .build();
    }

    /**
     * Builds a query by subject and predicate.
     */
    public static Query subjectAndPredicate(String id, String predicate) {
        return subjectAndPredicate(vf.createIRI(id), predicate);
    }
}