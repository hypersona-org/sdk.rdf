package org.hypersona.sdk.rdf.utils;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;

import java.net.URI;
import java.time.OffsetDateTime;

/**
 * Utility class for working with RDF triples
 */
public class RdfUtils {

	private RdfUtils() {}
    
	/**
	 * Clones a model.
	 *
	 * @return an exact copy that's equal but not identical to the given input Model
	 */
	public static Model clone(Model input) {
    	var builder = new ModelBuilder();
    	var clone = builder.build();
		clone.addAll(input);
    	return clone;
    }
    
    /**
     * Adds a statement to the given model.  This changes the input model.  This assumes
     * the value is a literal.
     * 
     * @return the input model
     */
    public static Model addStatement(Model m, String subject, String pred, String object) {
        var vf = SimpleValueFactory.getInstance();
        m.add(vf.createIRI(subject), vf.createIRI(pred), vf.createLiteral(object));
        return m; 
    }

	/**
	 * Adds a DateTime statement to the given model.  This changes the input model.  This assumes
	 * the value is a literal.
	 *
	 * @return the input model
	 */
	public static Model addStatement(Model m, String subject, String pred, OffsetDateTime object) {
		var vf = SimpleValueFactory.getInstance();
		m.add(vf.createIRI(subject), vf.createIRI(pred), vf.createLiteral(object));
		return m;
	}

    /**
     * Adds a statement to the given model.  This changes the input model.
     * 
     * @return the input model
     */
	public static Model addStatement(Model m, String subject, String pred, URI object) {
		var vf = SimpleValueFactory.getInstance();
		m.add(vf.createIRI(subject), vf.createIRI(pred), vf.createIRI(object.toString()));
		return m; 
	}
}
