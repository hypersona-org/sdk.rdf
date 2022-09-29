package org.hypersona.sdk.rdf.utils;

import com.apicatalog.rdf.*;
import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.util.ModelBuilder;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Utility class for working with RDF triples
 */
public class RdfUtils {

	private RdfUtils() {}
    
    /**
     * Converts from TitaniumLD RDF to Rdf4j model.  This is the
     * preferred datatype for this project, because it has a rich
     * featureset as opposed to Titanium RDF.
     */
    public static Model toModel(RdfDataset ds) {
    	var builder = new ModelBuilder();
    	// Add triples from the default graph, and each named graph
    	addTriplesFromGraph(builder.defaultGraph(), ds.getDefaultGraph());
    	ds.getGraphNames().forEach(g -> ds.getGraph(g).ifPresent(m -> addTriplesFromGraph(builder.namedGraph(toResource(g)), m)));
    	return builder.build().unmodifiable();
    }
    
    /**
     * Converts an Rdf4j model into a Titanium-ld dataset
     */
    public static RdfDataset fromModel(Model model) {
    	var ds = Rdf.createDataset();
    	model.forEach(stmt -> 
    	    ds.add(Rdf.createNQuad(Rdf.createTriple(toRdfResource(stmt.getSubject()), 
    	                                            Rdf.createIRI(stmt.getPredicate().stringValue()),
    	                                            getObject(stmt)), 
    	                           Optional.ofNullable(stmt.getContext()).map(RdfUtils::toRdfResource).orElse(null))));
    	return ds;
    }
    
    private static RdfValue getObject(Statement statement) {
    	var obj = statement.getObject();
    	if(obj.isResource()) {
            return toRdfResource((Resource)obj);
        } else if(obj.isLiteral()) {
        	var lit = (Literal)obj;
        	return lit.getLanguage()
        			.map(l -> Rdf.createLangString(lit.stringValue(), l))
        			.orElseGet(() -> Rdf.createTypedString(lit.stringValue(), lit.getDatatype().toString()));
        } else {
			return Rdf.createValue(obj.stringValue());
		}
    }
    
    private static RdfResource toRdfResource(Resource res) {
    	if(res.isBNode()) {
    		return Rdf.createBlankNode(res.stringValue());
    	} else if(res.isIRI()) {
    		return Rdf.createIRI(res.stringValue());
    	} else {
			return Rdf.createResource(res.stringValue());
		}
    }
    
    private static void addTriplesFromGraph(ModelBuilder builder, RdfGraph graph) {
    	graph.toList().forEach(t -> builder.add(toResource(t.getSubject()), (IRI)toValue(t.getPredicate()), toValue(t.getObject())));
    }

    private static final String BNODE_PREFIX = "_:";
    
    private static Value toValue(RdfValue res) {
    	var vf = SimpleValueFactory.getInstance();
    	if (res.isBlankNode()) {
    		// Strip the prefix, because otherwise it gets double-wrapped
    		var val = res.getValue();
    		if (val.startsWith(BNODE_PREFIX)) {
    			val = val.substring(BNODE_PREFIX.length());
    		}
    		return vf.createBNode(val);
    	}
    	if (res.isIRI()) {
    		return vf.createIRI(res.getValue());
    	}
    	if (res.isLiteral()) {
    	    var literal = res.asLiteral();
    	    // If it's a lang string, invoke different constructor
    	    return literal.getLanguage()
    	    		.map(l -> vf.createLiteral(literal.getValue(), l))
    	    		.orElseGet(() -> vf.createLiteral(literal.getValue(), vf.createIRI(literal.getDatatype())));
    	}
    	return vf.createLiteral(res.getValue());
    }

    private static Resource toResource(RdfResource res) {
    	var val = toValue(res);
    	if (val instanceof Resource r) {
    		return r;
    	}
    	throw new IllegalArgumentException("Resource must be either a BNode or an IRI: " + res);
    }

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
	 * Adds a DateTime statement to the given model.  This changes the input model.  This assumes
	 * the value is a literal.
	 *
	 * @return the input model
	 * @deprecated use addStatement instead
	 */
	@Deprecated
    public static Model addDateTime(Model m, String subject, String pred, OffsetDateTime object) {
		return addStatement(m, subject, pred, object);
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
